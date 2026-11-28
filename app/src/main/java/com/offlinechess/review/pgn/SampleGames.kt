package com.offlinechess.review.pgn

data class SamplePgnEntry(
    val title: String,
    val subtitle: String,
    val pgn: String
)

object SampleGames {
    val all: List<SamplePgnEntry> = listOf(
        SamplePgnEntry(
            title = "The Opera Game (Morphy, 1858)",
            subtitle = "Iconic piece & Queen sacrifices (Brilliant !! showcase)",
            pgn = """
                [Event "Paris Opera"]
                [Site "Paris FRA"]
                [Date "1858.??.??"]
                [White "Paul Morphy"]
                [Black "Duke Karl / Count Isouard"]
                [Result "1-0"]
                [ECO "C41"]
                [Opening "Philidor Defense"]

                1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6
                7. Qb3 Qe7 8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7
                12. O-O-O Rd8 13. Rxd7 Rxd7 14. Rd1 Qe6 15. Bxd7+ Nxd7
                16. Qb8+ Nxb8 17. Rd8# 1-0
            """.trimIndent()
        ),
        SamplePgnEntry(
            title = "Chess.com Annotated Rapid Game",
            subtitle = "Includes [%clk] timestamps, tactical mistakes & blunders",
            pgn = """
                [Event "Live Chess"]
                [Site "Chess.com"]
                [Date "2025.03.14"]
                [White "TacticalOwl"]
                [Black "EndgameFox"]
                [Result "1-0"]
                [WhiteElo "1580"]
                [BlackElo "1565"]
                [TimeControl "600"]
                [ECO "C50"]

                1. e4 {[%clk 0:09:58.4]} 1... e5 {[%clk 0:09:57.1]}
                2. Nf3 {[%clk 0:09:55.9]} 2... Nc6 {[%clk 0:09:54.2]}
                3. Bc4 {[%clk 0:09:53.0]} 3... Bc5 {[%clk 0:09:50.8]}
                4. c3 {[%clk 0:09:49.1]} 4... Nf6 {[%clk 0:09:45.6]}
                5. d4 {[%clk 0:09:44.0]} 5... exd4 {[%clk 0:09:38.2]}
                6. cxd4 {[%clk 0:09:42.5]} 6... Bb4+ {[%clk 0:09:33.0]}
                7. Bd2 {[%clk 0:09:39.8]} 7... Bxd2+ {[%clk 0:09:20.4]}
                8. Nbxd2 {[%clk 0:09:36.2]} 8... d5 {[%clk 0:09:05.1]}
                9. exd5 {[%clk 0:09:28.9]} 9... Nxd5 {[%clk 0:08:59.3]}
                10. Qb3 {[%clk 0:09:15.4]} 10... Nce7 {[%clk 0:08:30.2]}
                11. O-O {[%clk 0:09:08.0]} 11... O-O {[%clk 0:08:19.7]}
                12. Rfe1 {[%clk 0:08:54.3]} 12... c6 {[%clk 0:08:02.1]}
                13. Ne4 {[%clk 0:08:40.6]} 13... Qb6 {[%clk 0:07:38.5]}
                14. Qa3 {[%clk 0:08:12.0]} 14... Bg4 {[%clk 0:07:04.8]}
                15. Ne5 {[%clk 0:07:55.2]} 15... Qxd4 {[%clk 0:06:31.9]}
                16. Nxg4 {[%clk 0:07:33.1]} 16... Qxc4 {[%clk 0:06:22.4]}
                17. Nef6+ {[%clk 0:07:05.0]} 17... Nxf6 {[%clk 0:06:01.0]}
                18. Nxf6+ {[%clk 0:07:02.4]} 18... gxf6 {[%clk 0:05:54.3]}
                19. Qxe7 {[%clk 0:06:58.1]} 1-0
            """.trimIndent()
        ),
        SamplePgnEntry(
            title = "Greek Gift Blunder vs Defense",
            subtitle = "Demonstrates sharp attacking sacrifices and defensive misses",
            pgn = """
                [Event "Lichess Classical"]
                [Site "https://lichess.org/sample01"]
                [Date "2025.02.02"]
                [White "ClubAttack"]
                [Black "SolidDefender"]
                [Result "1-0"]
                [WhiteElo "1720"]
                [BlackElo "1705"]
                [ECO "C00"]

                1. e4 e6 2. d4 d5 3. e5 c5 4. c3 Nc6 5. Nf3 Qb6 6. Bd3 Bd7
                7. O-O cxd4 8. cxd4 Nxd4 9. Nxd4 Qxd4 10. Nc3 Qxe5 11. Re1 Qd6
                12. Nb5 Bxb5 13. Bxb5+ Kd8 14. Qf3 Nf6 15. Bf4 Qb6 16. a4 Bd6
                17. Bxd6 Qxd6 18. Rac1 a6 19. Bf1 Rc8 20. Rxc8+ Kxc8 21. Qc3+ Kb8
                22. Rc1 1-0
            """.trimIndent()
        ),
        SamplePgnEntry(
            title = "Fried Liver & Mate Blunder",
            subtitle = "Short tactical game with variation sidelines",
            pgn = """
                [Event "Casual Game"]
                [Site "Local"]
                [White "KnightRider"]
                [Black "PawnStorm"]
                [Result "1-0"]
                [ECO "C57"]

                1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. Ng5 d5 5. exd5 Nxd5
                (5... Na5 6. Bb5+ c6 7. dxc6 bxc6 8. Be2)
                6. Nxf7 Kxf7 7. Qf3+ Ke6 8. Nc3 Nce7 9. d4 c6 10. Bg5 h6
                11. Bxe7 Bxe7 12. O-O-O Rf8 13. Qe4 Bg5+ 14. Kb1 Rf4
                15. Qxe5+ Kf7 16. Nxd5 cxd5 17. Bxd5+ Kf8 18. Rhe1 Rf5
                19. Qe4 Rxd5 20. Qh7 Bf5 21. Qh8+ Kf7 22. Qxd8 Raxd8 1-0
            """.trimIndent()
        )
    )
}
