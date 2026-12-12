package com.offlinechess.review.chess

/**
 * Curated offline Openings repertoire (King's Indian Defense & Scandinavian Defense)
 * and interactive Tactical Puzzles library.
 */
data class OpeningVariation(
    val id: String,
    val eco: String,
    val name: String,
    val movesSan: List<String>,
    val summary: String,
    val keyIdeas: List<String>
) {
    fun formattedMoves(): String {
        val sb = StringBuilder()
        movesSan.forEachIndexed { idx, san ->
            if (idx % 2 == 0) {
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append("${idx / 2 + 1}. ")
            } else {
                sb.append(' ')
            }
            sb.append(san)
        }
        return sb.toString()
    }

    fun toPgn(familyName: String): String = buildString {
        appendLine("[Event \"$familyName: $name\"]")
        appendLine("[Site \"Brilliant Analyser Openings\"]")
        appendLine("[White \"White\"]")
        appendLine("[Black \"Black\"]")
        appendLine("[ECO \"$eco\"]")
        appendLine("[Opening \"$familyName: $name\"]")
        appendLine("[Result \"*\"]")
        appendLine()
        append(formattedMoves())
        append(" *")
    }
}

data class OpeningFamily(
    val id: String,
    val name: String,
    val ecoRange: String,
    val recommendedSide: PieceColor,
    val tagline: String,
    val overview: String,
    val variations: List<OpeningVariation>
)

enum class PuzzleDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard")
}

data class ChessPuzzle(
    val id: String,
    val title: String,
    val theme: String,
    val difficulty: PuzzleDifficulty,
    val fen: String,
    val solutionUci: List<String>,
    val hint: String,
    val explanation: String
) {
    val sideToMove: PieceColor
        get() = if (fen.split(' ').getOrNull(1) == "b") PieceColor.BLACK else PieceColor.WHITE

    fun toPgn(): String = buildString {
        appendLine("[Event \"Puzzle: $title\"]")
        appendLine("[Site \"Brilliant Analyser Puzzles\"]")
        appendLine("[White \"White\"]")
        appendLine("[Black \"Black\"]")
        appendLine("[SetUp \"1\"]")
        appendLine("[FEN \"$fen\"]")
        appendLine("[Result \"*\"]")
        appendLine()
        append("*")
    }
}

object OpeningCatalog {
    val families: List<OpeningFamily> = listOf(
        OpeningFamily(
            id = "kings_indian",
            name = "King's Indian Defense",
            ecoRange = "E60–E99",
            recommendedSide = PieceColor.BLACK,
            tagline = "Hypermodern counterattack with ...Bg7, ...O-O, and a fierce kingside storm.",
            overview = "Black allows White to build a broad pawn center with d4, c4, and e4, then strikes back with ...e5 or ...c5 while launching a kingside attack led by ...f5.",
            variations = listOf(
                OpeningVariation(
                    id = "kid_classical",
                    eco = "E97",
                    name = "Classical Main Line (Mar del Plata)",
                    movesSan = listOf(
                        "d4", "Nf6", "c4", "g6", "Nc3", "Bg7", "e4", "d6",
                        "Nf3", "O-O", "Be2", "e5", "O-O", "Nc6", "d5", "Ne7"
                    ),
                    summary = "The signature opposite-wing race: White attacks on the queenside while Black storms the kingside.",
                    keyIdeas = listOf(
                        "After 8. d5 Ne7, Black prepares ...Nd7 and ...f5 to unleash a kingside pawn storm.",
                        "White aims for b4, c5, and Rc1 to break through on the queenside first.",
                        "Black's dark-squared bishop on g7 supports ...f5 and guards the kingside."
                    )
                ),
                OpeningVariation(
                    id = "kid_samisch",
                    eco = "E81",
                    name = "Sämisch Variation",
                    movesSan = listOf(
                        "d4", "Nf6", "c4", "g6", "Nc3", "Bg7", "e4", "d6",
                        "f3", "O-O", "Be3", "e5", "d5", "c6"
                    ),
                    summary = "White fortifies e4 with f3 and prepares a sharp kingside clamp or queenside castling.",
                    keyIdeas = listOf(
                        "5. f3 locks down g4 and supports Be3, Qd2, and g4.",
                        "Black counterattacks the d5 chain early with ...c6, ...b5, or ...Nh5 and ...f5.",
                        "Watch for tactical breaks on the dark squares before White finishes development."
                    )
                ),
                OpeningVariation(
                    id = "kid_four_pawns",
                    eco = "E76",
                    name = "Four Pawns Attack",
                    movesSan = listOf(
                        "d4", "Nf6", "c4", "g6", "Nc3", "Bg7", "e4", "d6",
                        "f4", "O-O", "Nf3", "c5", "d5", "e6"
                    ),
                    summary = "White seizes maximum space with c4-d4-e4-f4; Black undermines the overextended center.",
                    keyIdeas = listOf(
                        "Strike immediately with ...c5 and ...e6 before White consolidates.",
                        "Opening the e-file and long dark diagonal punishes White's loose central pawns.",
                        "Active piece play matters more than holding static pawn structure."
                    )
                ),
                OpeningVariation(
                    id = "kid_fianchetto",
                    eco = "E62",
                    name = "Fianchetto Variation",
                    movesSan = listOf(
                        "d4", "Nf6", "c4", "g6", "Nf3", "Bg7", "g3", "O-O",
                        "Bg2", "d6", "O-O", "Nc6", "Nc3", "a6"
                    ),
                    summary = "A solid positional duel where White mirrors Black's fianchetto and neutralizes the g7 bishop.",
                    keyIdeas = listOf(
                        "White avoids early e4 to keep the g2 bishop's diagonal open.",
                        "Black uses ...Nc6, ...a6, and ...Rb8 to fight for ...b5 and ...e5.",
                        "Expect rich maneuvering rather than all-out kingside sacrifices."
                    )
                )
            )
        ),
        OpeningFamily(
            id = "scandinavian",
            name = "Scandinavian Defense",
            ecoRange = "B01",
            recommendedSide = PieceColor.BLACK,
            tagline = "Immediate central confrontation with 1...d5 leading to clean, practical structures.",
            overview = "Black challenges White's e4 pawn on move one, steering the game into solid Caro-Kann-like pawn structures or dynamic piece-play gambits.",
            variations = listOf(
                OpeningVariation(
                    id = "scand_main_qa5",
                    eco = "B01",
                    name = "Main Line (3...Qa5)",
                    movesSan = listOf(
                        "e4", "d5", "exd5", "Qxd5", "Nc3", "Qa5", "d4", "Nf6",
                        "Nf3", "c6", "Bc4", "Bf5"
                    ),
                    summary = "The classical Scandinavian: Black pins the c3 knight, develops ...Bf5 outside the pawn chain, and builds a fortress.",
                    keyIdeas = listOf(
                        "Develop the light-squared bishop to f5 or g4 before playing ...e6.",
                        "A c6-e6 pawn chain leaves Black with zero structural weaknesses.",
                        "The queen on a5 keeps pressure on e5 and often retreats safely to c7."
                    )
                ),
                OpeningVariation(
                    id = "scand_qd6",
                    eco = "B01",
                    name = "Modern Queen Retreat (3...Qd6)",
                    movesSan = listOf(
                        "e4", "d5", "exd5", "Qxd5", "Nc3", "Qd6", "d4", "Nf6",
                        "Nf3", "a6", "g3", "Bg4"
                    ),
                    summary = "Flexible modern setup keeping the queen centralized while preventing Nb5 with ...a6.",
                    keyIdeas = listOf(
                        "3...Qd6 keeps the a5 square free and eyes the d4 pawn and kingside.",
                        "5...a6 stops Nb5 harassment and prepares ...Nc6 or ...b5.",
                        "Black aims for rapid development with ...Bg4, ...Nc6, and ...O-O-O."
                    )
                ),
                OpeningVariation(
                    id = "scand_modern_nf6",
                    eco = "B01",
                    name = "Modern / Marshall Variation (2...Nf6)",
                    movesSan = listOf(
                        "e4", "d5", "exd5", "Nf6", "d4", "Nxd5", "Nf3", "Bg4",
                        "Be2", "e6", "O-O", "Be7"
                    ),
                    summary = "Black avoids early queen exposure and recaptures on d5 with the knight for smooth development.",
                    keyIdeas = listOf(
                        "Avoids losing tempos with the queen after Nc3.",
                        "Pins the f3 knight with ...Bg4 and prepares ...c5 to challenge White's d4 center.",
                        "Clean, harmonious piece placement with a safe king."
                    )
                ),
                OpeningVariation(
                    id = "scand_portuguese",
                    eco = "B01",
                    name = "Portuguese Gambit (3...Bg4)",
                    movesSan = listOf(
                        "e4", "d5", "exd5", "Nf6", "d4", "Bg4", "f3", "Bf5",
                        "Bb5+", "Nbd7", "c4", "e6"
                    ),
                    summary = "Sharp gambit line sacrificing the d5 pawn for rapid piece activity and open lines.",
                    keyIdeas = listOf(
                        "3...Bg4 provokes weakening moves like f3 before retreating to f5.",
                        "Black uses ...e6 and ...O-O-O to attack White's overextended pawn center.",
                        "Prioritize lead in development and open files over immediate material."
                    )
                )
            )
        )
    )
}

object PuzzleCatalog {
    val puzzles: List<ChessPuzzle> = listOf(
        ChessPuzzle(
            id = "puz_back_rank_1",
            title = "Back-Rank Checkmate",
            theme = "Mate in 1 · Back Rank",
            difficulty = PuzzleDifficulty.EASY,
            fen = "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1",
            solutionUci = listOf("d1d8"),
            hint = "Look at Black's trapped king behind the f7, g7, and h7 pawns.",
            explanation = "1. Rd8# delivers a classic back-rank checkmate because Black's own pawns block every escape square."
        ),
        ChessPuzzle(
            id = "puz_smothered_1",
            title = "Smothered Knight Mate",
            theme = "Mate in 1 · Smothered Mate",
            difficulty = PuzzleDifficulty.EASY,
            fen = "6rk/6pp/8/6N1/8/8/6PP/6K1 w - - 0 1",
            solutionUci = listOf("g5f7"),
            hint = "Black's king is completely boxed in on h8—find the knight check.",
            explanation = "1. Nf7# is a smothered mate: Black's rook and pawns trap the king on h8 with no piece able to capture the knight."
        ),
        ChessPuzzle(
            id = "puz_battery_1",
            title = "Queen & Bishop Battery",
            theme = "Mate in 1 · Battery",
            difficulty = PuzzleDifficulty.EASY,
            fen = "6k1/1b3ppp/6q1/8/8/8/5P1P/4R1K1 b - - 0 1",
            solutionUci = listOf("g6g2"),
            hint = "Black's bishop on b7 already aims straight at g2.",
            explanation = "1...Qg2# uses the long-diagonal bishop battery to deliver an unstoppable checkmate."
        ),
        ChessPuzzle(
            id = "puz_royal_fork",
            title = "Royal Knight Fork",
            theme = "Tactics · Knight Fork",
            difficulty = PuzzleDifficulty.EASY,
            fen = "4k3/pp3ppp/8/1q1N4/8/8/PP3PPP/6K1 w - - 0 1",
            solutionUci = listOf("d5c7", "e8d7", "c7b5"),
            hint = "Find a knight check that attacks both Black's king and queen.",
            explanation = "1. Nc7+ forks the king on e8 and the queen on b5, winning the queen after 1...Kd7 2. Nxb5."
        ),
        ChessPuzzle(
            id = "puz_anastasia",
            title = "Anastasia's Mate",
            theme = "Mate in 2 · Queen Sacrifice",
            difficulty = PuzzleDifficulty.MEDIUM,
            fen = "r6k/4N1pp/8/7Q/8/3R4/6PP/6K1 w - - 0 1",
            solutionUci = listOf("h5h7", "h8h7", "d3h3"),
            hint = "Your knight on e7 already cuts off g8 and g6. Open the h-file with a sacrifice!",
            explanation = "1. Qxh7+! forces 1...Kxh7, clearing the h-file for 2. Rh3#—the iconic Anastasia's Mate."
        ),
        ChessPuzzle(
            id = "puz_queen_sac_backrank",
            title = "Deflection on the Back Rank",
            theme = "Mate in 2 · Deflection",
            difficulty = PuzzleDifficulty.MEDIUM,
            fen = "r5k1/5ppp/8/8/8/8/4QPPP/4R1K1 w - - 0 1",
            solutionUci = listOf("e2e8", "a8e8", "e1e8"),
            hint = "Overload Black's sole back-rank defender on a8.",
            explanation = "1. Qxe8+! deflects the a8 rook with 1...Rxe8, allowing 2. Rxe8#."
        ),
        ChessPuzzle(
            id = "puz_opera_mate",
            title = "Morphy's Opera Mate",
            theme = "Mate in 2 · Queen Sacrifice",
            difficulty = PuzzleDifficulty.HARD,
            fen = "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w k - 1 16",
            solutionUci = listOf("b3b8", "d7b8", "d1d8"),
            hint = "Sacrifice the queen to drag the d7 knight off the d-file.",
            explanation = "Paul Morphy's famous 1858 finish: 1. Qb8+! Nxb8 2. Rd8#, supported by the g5 bishop."
        ),
        ChessPuzzle(
            id = "puz_bodens_mate",
            title = "Boden's Mate",
            theme = "Mate in 2 · Criss-Cross Bishops",
            difficulty = PuzzleDifficulty.HARD,
            fen = "2kr4/pp1p4/2p5/3Q4/5B2/8/4B1PP/6K1 w - - 0 1",
            solutionUci = listOf("d5c6", "b7c6", "e2a6"),
            hint = "Rip open the a6-c8 diagonal with a queen sacrifice on c6.",
            explanation = "1. Qxc6+! forces 1...bxc6, opening the dark diagonal for 2. Ba6#—the classic Boden's Mate."
        )
    )
}
