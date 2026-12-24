package nl.robbertvdzon.hkh.zoek.llm

// Het aanroepen van een taalmodel. Alles wat een model nodig heeft, zit in twee prompts.
interface LlmClient {
    fun complete(systemPrompt: String, userPrompt: String): LlmResponse
}
