package nl.robbertvdzon.llm.dashboard.impl

import nl.robbertvdzon.llm.common.NetworkConfig
import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.dashboard.Measurement
import nl.robbertvdzon.llm.dashboard.ModelStore
import nl.robbertvdzon.llm.dashboard.RunSettings
import nl.robbertvdzon.llm.dashboard.SavedModel
import nl.robbertvdzon.llm.dashboard.SessionData
import nl.robbertvdzon.llm.dashboard.SessionState
import nl.robbertvdzon.llm.dashboard.Status
import nl.robbertvdzon.llm.dashboard.TrainingSession
import nl.robbertvdzon.llm.model.ModelFactory
import nl.robbertvdzon.llm.model.TrainableNetwork
import nl.robbertvdzon.llm.training.NetworkTraining
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.random.Random

// Een epoch duurt minder dan een milliseconde; met deze pauze kun je meekijken en op pauze drukken.
private const val DELAY_PER_EPOCH_MS = 20L
private const val TOLERANCE = 1e-9

// Alle functies zijn @Synchronized: de training en de webserver werken in verschillende threads.
class TrainingSessionService(
    private val data: SessionData,
    private val seed: Int,
    private val models: ModelFactory,
    private val training: NetworkTraining,
    private val store: ModelStore,
) : TrainingSession {

    override val width = data.width
    override val height = data.height

    // Het vaste voorbeeld waarmee opslaan en laden gecontroleerd wordt.
    private val checkPixels = data.example(0).inputs

    private var settings = data.defaultSettings
    private var status = Status.READY
    private var epoch = 0
    private var trainingSet = emptyList<VectorExample>()
    private var validationSet = emptyList<VectorExample>()
    private var shuffle = Random(seed)
    private val measurements = mutableListOf<Measurement>()
    private lateinit var model: TrainableNetwork

    // Verandert bij iedere start of verder, zodat een oude trainingsthread stopt.
    private var run = 0

    init {
        reset(settings)
    }

    @Synchronized
    override fun state() = SessionState(status, epoch, settings, measurements.toList())

    override fun example(index: Int): VectorExample = data.example(index)

    @Synchronized
    override fun reset(settings: RunSettings) {
        prepareData(settings)
        model = models.randomNetwork(
            NetworkConfig(data.width * data.height, settings.hiddenCount, data.classCount),
            seed,
        )
        run++
        status = Status.READY
        epoch = 0
        measurements.clear()
        measurements += measure()
    }

    @Synchronized
    override fun start(settings: RunSettings) {
        reset(settings)
        train()
    }

    @Synchronized
    override fun pause() {
        if (status == Status.RUNNING) status = Status.PAUSED
    }

    @Synchronized
    override fun resume() {
        if (status == Status.PAUSED) train()
    }

    @Synchronized
    override fun predict(pixels: DoubleArray): DoubleArray = model.forward(pixels).probabilities

    @Synchronized
    override fun inputWeights(neuron: Int): DoubleArray {
        require(neuron in 0 until settings.hiddenCount) { "Neuron $neuron bestaat niet" }
        return DoubleArray(model.hiddenWeights.size) { pixel -> model.hiddenWeights[pixel][neuron] }
    }

    @Synchronized
    override fun largestInputWeight(): Double = model.hiddenWeights.maxOf { row -> row.maxOf { abs(it) } }

    @Synchronized
    override fun save(): String {
        val before = predict(checkPixels)
        store.save(SavedModel(model, settings, epoch, before))

        // Meteen teruglezen en vergelijken.
        val difference = largestDifference(before, store.load().model.forward(checkPixels).probabilities)
        check(difference <= TOLERANCE) { "Het opgeslagen model geeft andere kansen (verschil $difference)" }
        return "Opgeslagen in ${store.location}. Teruggelezen: alle 10 kansen gelijk (verschil $difference)."
    }

    @Synchronized
    override fun load(): String {
        val saved = store.load()
        val difference = largestDifference(saved.checkProbabilities, saved.model.forward(checkPixels).probabilities)
        check(difference <= TOLERANCE) { "Het geladen model geeft andere kansen (verschil $difference)" }

        prepareData(saved.settings)
        model = saved.model
        run++
        epoch = saved.epoch
        status = if (epoch < settings.epochs) Status.PAUSED else Status.DONE
        measurements.clear()
        measurements += measure()
        return "Geladen (epoch $epoch). Alle 10 kansen gelijk aan die bij het opslaan (verschil $difference)."
    }

    private fun prepareData(newSettings: RunSettings) {
        val datasets = data.datasets(newSettings)
        trainingSet = datasets.training
        validationSet = datasets.validation
        shuffle = Random(seed)
        settings = newSettings
    }

    private fun train() {
        status = Status.RUNNING
        val thisRun = ++run

        thread(isDaemon = true) {
            while (trainOneEpoch(thisRun)) {
                Thread.sleep(DELAY_PER_EPOCH_MS)
            }
        }
    }

    // Geeft false als deze run moet stoppen. Pauze werkt daardoor na een hele epoch.
    @Synchronized
    private fun trainOneEpoch(thisRun: Int): Boolean {
        if (thisRun != run || status != Status.RUNNING) return false

        // Iedere epoch een andere volgorde, anders zit in een batch steeds hetzelfde soort voorbeeld.
        training.train(model, trainingSet.shuffled(shuffle), 1, settings.learningRate, settings.batchSize)
        epoch++
        measurements += measure()
        if (epoch >= settings.epochs) status = Status.DONE
        return status == Status.RUNNING
    }

    private fun measure(): Measurement {
        fun score(examples: List<VectorExample>): Pair<Double, Int> {
            val predictions = examples.map { model.forward(it.inputs) to it.targetId }
            return predictions.map { (prediction, targetId) -> model.loss(prediction, targetId) }.average() to
                predictions.count { (prediction, targetId) -> prediction.predictedId == targetId }
        }

        val (trainingLoss, trainingCorrect) = score(trainingSet)
        val (validationLoss, validationCorrect) = score(validationSet)
        return Measurement(
            epoch,
            trainingLoss, trainingCorrect, trainingSet.size,
            validationLoss, validationCorrect, validationSet.size,
        )
    }

    private fun largestDifference(first: DoubleArray, second: DoubleArray): Double =
        first.indices.maxOf { abs(first[it] - second[it]) }
}
