package nl.robbertvdzon.tiktak.image

// Alles wat specifiek is voor de cijfers staat hier.
val digitConfig = ImageTaskConfig(
    title = "Cijfers van 5 x 7 pixels",
    width = 5,
    height = 7,
    drawings = listOf(
        Drawing(
            label = 0,
            rows = listOf(
                ".###.",
                "#...#",
                "#..##",
                "#.#.#",
                "##..#",
                "#...#",
                ".###.",
            ),
        ),
        Drawing(
            label = 1,
            rows = listOf(
                "..#..",
                ".##..",
                "..#..",
                "..#..",
                "..#..",
                "..#..",
                ".###.",
            ),
        ),
        Drawing(
            label = 2,
            rows = listOf(
                ".###.",
                "#...#",
                "....#",
                "...#.",
                "..#..",
                ".#...",
                "#####",
            ),
        ),
        Drawing(
            label = 3,
            rows = listOf(
                "####.",
                "....#",
                "....#",
                ".###.",
                "....#",
                "....#",
                "####.",
            ),
        ),
        Drawing(
            label = 4,
            rows = listOf(
                "...#.",
                "..##.",
                ".#.#.",
                "#..#.",
                "#####",
                "...#.",
                "...#.",
            ),
        ),
        Drawing(
            label = 5,
            rows = listOf(
                "#####",
                "#....",
                "####.",
                "....#",
                "....#",
                "#...#",
                ".###.",
            ),
        ),
        Drawing(
            label = 6,
            rows = listOf(
                "..##.",
                ".#...",
                "#....",
                "####.",
                "#...#",
                "#...#",
                ".###.",
            ),
        ),
        Drawing(
            label = 7,
            rows = listOf(
                "#####",
                "....#",
                "...#.",
                "..#..",
                ".#...",
                ".#...",
                ".#...",
            ),
        ),
        Drawing(
            label = 8,
            rows = listOf(
                ".###.",
                "#...#",
                "#...#",
                ".###.",
                "#...#",
                "#...#",
                ".###.",
            ),
        ),
        Drawing(
            label = 9,
            rows = listOf(
                ".###.",
                "#...#",
                "#...#",
                ".####",
                "....#",
                "...#.",
                ".##..",
            ),
        ),
    ),
)
