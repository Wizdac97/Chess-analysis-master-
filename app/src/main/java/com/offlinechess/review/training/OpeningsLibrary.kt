package com.offlinechess.review.training

import com.offlinechess.review.chess.PieceColor

/**
 * Curated offline repertoire of 36 major chess openings across all ECO families (A00–E99),
 * annotated ply-by-ply for interactive opening training and one-tap Stockfish study.
 */
object OpeningsLibrary {

    private fun ply(san: String, tip: String) = OpeningPly(san, tip)

    val all: List<OpeningLesson> = listOf(
        // === OPEN GAMES (1.e4 e5) ===
        OpeningLesson(
            id = "op_italian_giuoco_piano",
            eco = "C50",
            name = "Italian Game",
            variation = "Giuoco Piano",
            category = OpeningCategory.OPEN_1E4,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Classical central development targeting f7 while preparing a swift d4 push.",
            moves = listOf(
                ply("e4", "Claim the center and open diagonals for the queen and light-squared bishop."),
                ply("e5", "Black mirrors central space."),
                ply("Nf3", "Develop with tempo by attacking Black's e5 pawn."),
                ply("Nc6", "Black defends e5 naturally."),
                ply("Bc4", "Aim the bishop directly at the vulnerable f7 square."),
                ply("Bc5", "Black counters with symmetrical development."),
                ply("c3", "Prepare d4 to build a strong pawn center."),
                ply("Nf6", "Black attacks e4 and prepares castling."),
                ply("d4", "Strike the center with tempo against the c5 bishop."),
                ply("exd4", "Black captures to relieve tension."),
                ply("cxd4", "Recapture to establish a commanding central pawn duo.")
            )
        ),
        OpeningLesson(
            id = "op_italian_fried_liver",
            eco = "C57",
            name = "Italian Game",
            variation = "Fried Liver Attack",
            category = OpeningCategory.GAMBIT,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Sharp knight sacrifice on f7 that drags the Black king into the center.",
            moves = listOf(
                ply("e4", "Occupy the center immediately."),
                ply("e5", "Black meets e4 symmetrically."),
                ply("Nf3", "Attack the e5 pawn and prepare castling."),
                ply("Nc6", "Black defends e5."),
                ply("Bc4", "Target the f7 weakness."),
                ply("Nf6", "Two Knights Defense, attacking e4."),
                ply("Ng5", "Team up with Bc4 to attack f7 twice."),
                ply("d5", "Black blocks the bishop diagonal."),
                ply("exd5", "Capture on d5 to reopen the attack."),
                ply("Nxd5", "Black recaptures, allowing the famous sacrifice."),
                ply("Nxf7", "Sacrifice the knight to fork the queen and rook and expose the king!"),
                ply("Kxf7", "Black must take the knight."),
                ply("Qf3+", "Check the exposed king and pin the d5 knight twice.")
            )
        ),
        OpeningLesson(
            id = "op_ruy_lopez_morphy",
            eco = "C78",
            name = "Ruy Lopez",
            variation = "Morphy Defense",
            category = OpeningCategory.OPEN_1E4,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "The Spanish Opening builds enduring central pressure and kingside attacking chances.",
            moves = listOf(
                ply("e4", "Stake a central claim."),
                ply("e5", "Black claims equal central space."),
                ply("Nf3", "Develop and hit e5."),
                ply("Nc6", "Defend e5."),
                ply("Bb5", "Pin-pressure on the defender of e5."),
                ply("a6", "Morphy Defense asks the bishop to declare its intentions."),
                ply("Ba4", "Retreat while keeping pressure on the a4–e8 diagonal."),
                ply("Nf6", "Counterattack White's e4 pawn."),
                ply("O-O", "Castle swiftly—e4 is indirectly defended by Re1 tactics."),
                ply("Be7", "Black prepares to castle kingside."),
                ply("Re1", "Defend e4 solidly and threaten Bxc6 followed by Nxe5.")
            )
        ),
        OpeningLesson(
            id = "op_ruy_lopez_berlin",
            eco = "C65",
            name = "Ruy Lopez",
            variation = "Berlin Defense",
            category = OpeningCategory.OPEN_1E4,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.ADVANCED,
            summary = "Rock-solid championship weapon that neutralizes White's Spanish initiative.",
            moves = listOf(
                ply("e4", "White opens centrally."),
                ply("e5", "Establish equal central space."),
                ply("Nf3", "White attacks e5."),
                ply("Nc6", "Defend e5 solidly."),
                ply("Bb5", "White enters the Ruy Lopez."),
                ply("Nf6", "Counterattack e4 immediately with the Berlin Defense."),
                ply("O-O", "White castles and invites Nxe4."),
                ply("Nxe4", "Snatch the e4 pawn to steer toward the resilient Berlin endgame."),
                ply("d4", "White opens the e-file."),
                ply("Nd6", "Attack the b5 bishop while staying active."),
                ply("Bxc6", "White trades bishop for knight."),
                ply("dxc6", "Recapture toward the center and open the d-file for the queen.")
            )
        ),
        OpeningLesson(
            id = "op_scotch_game",
            eco = "C45",
            name = "Scotch Game",
            variation = "Classical Main Line",
            category = OpeningCategory.OPEN_1E4,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Immediate central breakthrough on move 3 for open lines and active pieces.",
            moves = listOf(
                ply("e4", "Control the center."),
                ply("e5", "Black responds symmetrically."),
                ply("Nf3", "Develop with an attack on e5."),
                ply("Nc6", "Defend e5."),
                ply("d4", "Strike the center immediately—the hallmark of the Scotch."),
                ply("exd4", "Black takes to avoid losing central ground."),
                ply("Nxd4", "Centralize the knight with an open board."),
                ply("Bc5", "Black puts pressure on d4."),
                ply("Be3", "Support d4 solidly and prepare Nc3."),
                ply("Qf6", "Black intensifies pressure on d4."),
                ply("c3", "Anchor d4 firmly so the knight and bishop control the center.")
            )
        ),
        OpeningLesson(
            id = "op_vienna_gambit",
            eco = "C29",
            name = "Vienna Gambit",
            variation = "Modern Attack",
            category = OpeningCategory.GAMBIT,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Aggressive f4 thrust after Nc3 that seizes huge space and a rapid kingside attack.",
            moves = listOf(
                ply("e4", "Occupy the center."),
                ply("e5", "Black replies e5."),
                ply("Nc3", "Develop flexibly and guard e4 before pushing f4."),
                ply("Nf6", "Black develops and attacks e4."),
                ply("f4", "Launch the Vienna Gambit to undermine Black's center."),
                ply("d5", "Black's principled central counterstrike."),
                ply("fxe5", "Capture on e5 and kick the f6 knight."),
                ply("Nxe4", "Black jumps to e4."),
                ply("Nf3", "Develop harmoniously and control d4 and h4."),
                ply("Be7", "Black prepares castling."),
                ply("d4", "Establish an imposing central pawn chain.")
            )
        ),
        OpeningLesson(
            id = "op_kings_gambit",
            eco = "C36",
            name = "King's Gambit",
            variation = "Accepted Modern",
            category = OpeningCategory.GAMBIT,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Classic romantic gambit trading the f-pawn for rapid development and an open f-file.",
            moves = listOf(
                ply("e4", "Claim central space."),
                ply("e5", "Black responds e5."),
                ply("f4", "Offer the f-pawn to deflect e5 and open the f-file."),
                ply("exf4", "Black accepts the gambit."),
                ply("Nf3", "Stop Qh4+ and develop naturally."),
                ply("d5", "Black counterstrikes in the center."),
                ply("exd5", "Open lines for the pieces."),
                ply("Nf6", "Black develops toward d5."),
                ply("Bc4", "Target f7 and prepare castling."),
                ply("Nxd5", "Black regains the pawn."),
                ply("O-O", "Castle immediately so the rook dominates the half-open f-file.")
            )
        ),
        OpeningLesson(
            id = "op_evans_gambit",
            eco = "C51",
            name = "Evans Gambit",
            variation = "Accepted Line",
            category = OpeningCategory.GAMBIT,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Sacrifice the b4 pawn to gain blazing tempos, a massive center, and a fierce attack.",
            moves = listOf(
                ply("e4", "Open the center."),
                ply("e5", "Black responds symmetrically."),
                ply("Nf3", "Develop and hit e5."),
                ply("Nc6", "Defend e5."),
                ply("Bc4", "Italian bishop targeting f7."),
                ply("Bc5", "Black develops the bishop actively."),
                ply("b4", "Offer the b-pawn to deflect the c5 bishop with tempo!"),
                ply("Bxb4", "Black accepts the pawn."),
                ply("c3", "Kick the bishop again while preparing d4."),
                ply("Ba5", "Black retreats along the diagonal."),
                ply("d4", "Seize the full center with rapid piece mobilization.")
            )
        ),
        OpeningLesson(
            id = "op_petrov_defense",
            eco = "C42",
            name = "Petrov's Defense",
            variation = "Classical Symmetry",
            category = OpeningCategory.OPEN_1E4,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Counterattacking response to 2.Nf3 that avoids Ruy Lopez and Italian attacks.",
            moves = listOf(
                ply("e4", "White plays e4."),
                ply("e5", "Match central space."),
                ply("Nf3", "White attacks e5."),
                ply("Nf6", "Counterattack e4 directly instead of defending passively."),
                ply("Nxe5", "White captures e5."),
                ply("d6", "Crucial! Always kick the knight first before taking on e4."),
                ply("Nf3", "White retreats the knight."),
                ply("Nxe4", "Now safely regain the e4 pawn."),
                ply("d4", "White grabs central space."),
                ply("d5", "Anchor the strong knight on e4.")
            )
        ),
        OpeningLesson(
            id = "op_four_knights_scotch",
            eco = "C47",
            name = "Four Knights Game",
            variation = "Scotch Four Knights",
            category = OpeningCategory.OPEN_1E4,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Harmonious knight development followed by an energetic central d4 break.",
            moves = listOf(
                ply("e4", "Control d5 and f5."),
                ply("e5", "Black mirrors."),
                ply("Nf3", "Develop the kingside knight."),
                ply("Nc6", "Black defends e5."),
                ply("Nc3", "Develop the second knight cleanly."),
                ply("Nf6", "Four Knights symmetry."),
                ply("d4", "Break the symmetry and open the center."),
                ply("exd4", "Black exchanges."),
                ply("Nxd4", "Active central knight."),
                ply("Bb4", "Black pins the c3 knight."),
                ply("Nxc6", "Damage Black's pawn structure before defending e4.")
            )
        ),
        OpeningLesson(
            id = "op_philidor_defense",
            eco = "C41",
            name = "Philidor Defense",
            variation = "Hanham Setup",
            category = OpeningCategory.OPEN_1E4,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Solid pawn-chain defense that keeps pieces coordinated before counterattacking.",
            moves = listOf(
                ply("e4", "White claims the center."),
                ply("e5", "Occupy e5."),
                ply("Nf3", "White attacks e5."),
                ply("d6", "Defend e5 solidly with the d-pawn."),
                ply("d4", "White expands in the center."),
                ply("Nd7", "Reinforce e5 without blocking the c-pawn."),
                ply("Bc4", "White eyes f7."),
                ply("c6", "Control d5 and b5 while preparing Be7."),
                ply("O-O", "White castles."),
                ply("Be7", "Develop cleanly and prepare Ngf6 and O-O.")
            )
        ),

        // === SEMI-OPEN GAMES (1.e4 vs non-e5) ===
        OpeningLesson(
            id = "op_sicilian_najdorf",
            eco = "B90",
            name = "Sicilian Defense",
            variation = "Najdorf Variation",
            category = OpeningCategory.SEMI_OPEN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.ADVANCED,
            summary = "The ultimate fighting weapon against 1.e4—controls b5 and keeps dynamic flexibility.",
            moves = listOf(
                ply("e4", "White opens 1.e4."),
                ply("c5", "Fight for d4 asymmetrically from move one."),
                ply("Nf3", "White prepares d4."),
                ply("d6", "Control e5 and keep the pawn structure compact."),
                ply("d4", "White opens the center."),
                ply("cxd4", "Trade a flank pawn for White's center pawn."),
                ply("Nxd4", "White recaptures."),
                ply("Nf6", "Develop with tempo against e4."),
                ply("Nc3", "White defends e4."),
                ply("a6", "The signature Najdorf move: stops Bb5/Nb5 and prepares e5 or b5!")
            )
        ),
        OpeningLesson(
            id = "op_sicilian_dragon",
            eco = "B70",
            name = "Sicilian Defense",
            variation = "Dragon Variation",
            category = OpeningCategory.SEMI_OPEN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Fianchetto the dark-squared bishop on g7 to unleash devastating long-diagonal fire.",
            moves = listOf(
                ply("e4", "White plays e4."),
                ply("c5", "Enter the Sicilian Defense."),
                ply("Nf3", "White develops."),
                ply("d6", "Prepare Nf6 and control e5."),
                ply("d4", "White breaks in the center."),
                ply("cxd4", "Capture the d-pawn."),
                ply("Nxd4", "White recaptures."),
                ply("Nf6", "Attack e4 with tempo."),
                ply("Nc3", "White defends e4."),
                ply("g6", "Prepare the Dragon bishop on g7."),
                ply("Be3", "White sets up the Yugoslav Attack."),
                ply("Bg7", "Unleash the monster bishop along the h8–a1 diagonal.")
            )
        ),
        OpeningLesson(
            id = "op_sicilian_alapin",
            eco = "B22",
            name = "Sicilian Defense",
            variation = "Alapin Variation",
            category = OpeningCategory.SEMI_OPEN,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Practical anti-Sicilian that sidesteps mountains of theory and builds a clean center.",
            moves = listOf(
                ply("e4", "Claim central space."),
                ply("c5", "Black plays the Sicilian."),
                ply("c3", "Prepare d4 so you can recapture with a pawn."),
                ply("Nf6", "Black attacks e4 immediately."),
                ply("e5", "Gain space and push the knight away."),
                ply("Nd5", "Black centralizes the knight."),
                ply("d4", "Claim a commanding pawn center."),
                ply("cxd4", "Black exchanges."),
                ply("Nf3", "Develop smoothly before recapturing or attacking."),
                ply("Nc6", "Black develops."),
                ply("cxd4", "Restore a strong, well-supported central duo.")
            )
        ),
        OpeningLesson(
            id = "op_sicilian_sveshnikov",
            eco = "B33",
            name = "Sicilian Defense",
            variation = "Sveshnikov Variation",
            category = OpeningCategory.SEMI_OPEN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.ADVANCED,
            summary = "Bold 5...e5 thrust accepts a backward d6 pawn in exchange for hyper-active piece play.",
            moves = listOf(
                ply("e4", "White opens e4."),
                ply("c5", "Sicilian counterplay."),
                ply("Nf3", "White develops."),
                ply("Nc6", "Develop the queenside knight first."),
                ply("d4", "White opens the center."),
                ply("cxd4", "Trade flank pawn for center pawn."),
                ply("Nxd4", "White recaptures."),
                ply("Nf6", "Hit e4 with tempo."),
                ply("Nc3", "White defends e4."),
                ply("e5", "Kick the d4 knight aggressively and seize central space!"),
                ply("Ndb5", "White aims at the d6 outpost."),
                ply("d6", "Cover d6 and prepare to challenge b5 with a6.")
            )
        ),
        OpeningLesson(
            id = "op_sicilian_smith_morra",
            eco = "B21",
            name = "Sicilian Defense",
            variation = "Smith-Morra Gambit",
            category = OpeningCategory.GAMBIT,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Sacrifice a pawn for blistering open-file development and direct attacks on f7 and d6.",
            moves = listOf(
                ply("e4", "Take the center."),
                ply("c5", "Black plays the Sicilian."),
                ply("d4", "Strike immediately."),
                ply("cxd4", "Black takes."),
                ply("c3", "Offer the c-pawn for rapid lead in development."),
                ply("dxc3", "Black accepts the gambit."),
                ply("Nxc3", "Develop the knight to its ideal square with open c- and d-files."),
                ply("Nc6", "Black develops."),
                ply("Nf3", "Develop swiftly."),
                ply("d6", "Black shores up e5."),
                ply("Bc4", "Target f7 and clear the way for O-O and Qe2/Rd1.")
            )
        ),
        OpeningLesson(
            id = "op_french_advance",
            eco = "C02",
            name = "French Defense",
            variation = "Advance Variation",
            category = OpeningCategory.SEMI_OPEN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Counterattack White's fixed d4–e5 pawn chain at its base with ...c5 and ...Qb6.",
            moves = listOf(
                ply("e4", "White plays e4."),
                ply("e6", "Prepare a well-supported ...d5 break."),
                ply("d4", "White takes full center."),
                ply("d5", "Challenge e4 immediately."),
                ply("e5", "White locks the center for a space advantage."),
                ply("c5", "Strike the base of White's pawn chain at d4!"),
                ply("c3", "White bolsters d4."),
                ply("Nc6", "Pile pressure onto the d4 square."),
                ply("Nf3", "White develops."),
                ply("Qb6", "Triple-pressure d4 and eye the b2 pawn.")
            )
        ),
        OpeningLesson(
            id = "op_french_winawer",
            eco = "C15",
            name = "French Defense",
            variation = "Winawer Variation",
            category = OpeningCategory.SEMI_OPEN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.ADVANCED,
            summary = "Sharp pin with ...Bb4 that doubles White's c-pawns and sparks unbalanced battles.",
            moves = listOf(
                ply("e4", "White opens e4."),
                ply("e6", "French Defense."),
                ply("d4", "White takes space."),
                ply("d5", "Challenge e4."),
                ply("Nc3", "White defends e4 with the knight."),
                ply("Bb4", "Pin the c3 knight to undermine e4!"),
                ply("e5", "White pushes past the tension."),
                ply("c5", "Hit White's central d4 base immediately."),
                ply("a3", "White questions the bishop."),
                ply("Bxc3+", "Inflict doubled c-pawns before retreating."),
                ply("bxc3", "White recaptures."),
                ply("Ne7", "Flexible development toward f5 or g6 without blocking f6.")
            )
        ),
        OpeningLesson(
            id = "op_caro_kann_classical",
            eco = "B18",
            name = "Caro-Kann Defense",
            variation = "Classical Variation",
            category = OpeningCategory.SEMI_OPEN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Ultra-reliable structure where Black's light-squared bishop escapes outside the pawn chain.",
            moves = listOf(
                ply("e4", "White plays e4."),
                ply("c6", "Prepare ...d5 without trapping the c8 bishop."),
                ply("d4", "White claims the center."),
                ply("d5", "Contest e4 directly."),
                ply("Nc3", "White defends e4."),
                ply("dxe4", "Release tension cleanly."),
                ply("Nxe4", "White recaptures centrally."),
                ply("Bf5", "Develop the light-squared bishop actively with tempo!"),
                ply("Ng3", "White attacks the bishop."),
                ply("Bg6", "Retreat to a safe, commanding diagonal.")
            )
        ),
        OpeningLesson(
            id = "op_caro_kann_advance",
            eco = "B12",
            name = "Caro-Kann Defense",
            variation = "Advance Variation",
            category = OpeningCategory.SEMI_OPEN,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Gain kingside space with 3.e5 and challenge Black's bishop with quick piece play.",
            moves = listOf(
                ply("e4", "Claim central space."),
                ply("c6", "Black chooses the Caro-Kann."),
                ply("d4", "Build a broad pawn center."),
                ply("d5", "Black strikes e4."),
                ply("e5", "Seize space on the kingside and restrict Black's g8 knight."),
                ply("Bf5", "Black develops the bishop outside the chain."),
                ply("Nf3", "The Short Variation—calm, strong development."),
                ply("e6", "Black solidifies d5."),
                ply("Be2", "Prepare O-O while keeping c4 options open."),
                ply("Nd7", "Black prepares ...c5."),
                ply("O-O", "Tuck the king away safely before opening lines.")
            )
        ),
        OpeningLesson(
            id = "op_scandinavian_main",
            eco = "B01",
            name = "Scandinavian Defense",
            variation = "Qa5 Main Line",
            category = OpeningCategory.SEMI_OPEN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Direct 1...d5 immediately resolves central tension and leads to clean piece development.",
            moves = listOf(
                ply("e4", "White opens e4."),
                ply("d5", "Challenge the e4 pawn on move one!"),
                ply("exd5", "White captures."),
                ply("Qxd5", "Recapture immediately with the queen."),
                ply("Nc3", "White gains a tempo on the queen."),
                ply("Qa5", "Pin the c3 knight and step safely to the queenside."),
                ply("d4", "White claims the center."),
                ply("Nf6", "Develop naturally and control e4."),
                ply("Nf3", "White develops."),
                ply("Bf5", "Activate the light-squared bishop before playing ...e6.")
            )
        ),
        OpeningLesson(
            id = "op_pirc_defense",
            eco = "B07",
            name = "Pirc Defense",
            variation = "Austrian Setup",
            category = OpeningCategory.SEMI_OPEN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Hypermodern counterattack that invites White to overextend before undermining the center.",
            moves = listOf(
                ply("e4", "White takes space."),
                ply("d6", "Flexible hypermodern start."),
                ply("d4", "White builds a broad center."),
                ply("Nf6", "Develop and pressure e4."),
                ply("Nc3", "White defends e4."),
                ply("g6", "Prepare to fianchetto the bishop on g7."),
                ply("f4", "White launches the sharp Austrian Attack."),
                ply("Bg7", "Aim the bishop directly at White's d4 pawn."),
                ply("Nf3", "White develops."),
                ply("O-O", "Castle quickly before striking back with ...c5.")
            )
        ),
        OpeningLesson(
            id = "op_alekhine_defense",
            eco = "B03",
            name = "Alekhine's Defense",
            variation = "Modern Variation",
            category = OpeningCategory.SEMI_OPEN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Provoke White's central pawns forward so they become targets for piece counterplay.",
            moves = listOf(
                ply("e4", "White plays e4."),
                ply("Nf6", "Provoke e5 immediately!"),
                ply("e5", "White chases the knight."),
                ply("Nd5", "Step into the center."),
                ply("d4", "White expands."),
                ply("d6", "Undermine White's advanced e5 pawn right away."),
                ply("Nf3", "White develops cleanly."),
                ply("Bg4", "Pin the f3 knight to intensify pressure on e5."),
                ply("Be2", "White unpins."),
                ply("e6", "Solidify d5 and open the f8 bishop.")
            )
        ),

        // === CLOSED GAMES (1.d4 d5) ===
        OpeningLesson(
            id = "op_qgd_orthodox",
            eco = "D37",
            name = "Queen's Gambit Declined",
            variation = "Classical Main Line",
            category = OpeningCategory.CLOSED_1D4,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Timeless strategic battle for central control, development, and minority-attack plans.",
            moves = listOf(
                ply("d4", "Claim central space with protection from the queen."),
                ply("d5", "Black stands firm in the center."),
                ply("c4", "Offer the flank c-pawn to deflect Black's d5 pawn."),
                ply("e6", "Black declines and fortifies d5."),
                ply("Nc3", "Increase pressure on d5 and control e4."),
                ply("Nf6", "Black develops and defends d5."),
                ply("Bg5", "Pin the knight defending d5."),
                ply("Be7", "Black breaks the pin."),
                ply("e3", "Defend c4 and open the f1 bishop."),
                ply("O-O", "Black castles."),
                ply("Nf3", "Complete harmonious kingside development.")
            )
        ),
        OpeningLesson(
            id = "op_qga_main",
            eco = "D20",
            name = "Queen's Gambit Accepted",
            variation = "Central Expansion",
            category = OpeningCategory.CLOSED_1D4,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Punish Black's surrender of the center with active development and swift pawn recovery.",
            moves = listOf(
                ply("d4", "Occupy d4."),
                ply("d5", "Black mirrors."),
                ply("c4", "Challenge d5."),
                ply("dxc4", "Black accepts the pawn."),
                ply("Nf3", "Prevent ...e5 and prepare to win back c4 smoothly."),
                ply("Nf6", "Black develops."),
                ply("e3", "Open the bishop to recapture on c4 with tempo."),
                ply("e6", "Black prepares ...c5."),
                ply("Bxc4", "Regain the pawn while developing the bishop to an active diagonal."),
                ply("c5", "Black strikes d4."),
                ply("O-O", "Castle immediately for a comfortable lead in development.")
            )
        ),
        OpeningLesson(
            id = "op_slav_defense",
            eco = "D10",
            name = "Slav Defense",
            variation = "Main Line",
            category = OpeningCategory.CLOSED_1D4,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Reinforce d5 with ...c6 so Black's light-squared bishop stays free and active.",
            moves = listOf(
                ply("d4", "White plays d4."),
                ply("d5", "Claim d5."),
                ply("c4", "White offers the Queen's Gambit."),
                ply("c6", "Support d5 while keeping the c8–h3 diagonal open."),
                ply("Nf3", "White develops."),
                ply("Nf6", "Develop and control e4."),
                ply("Nc3", "White pressures d5."),
                ply("dxc4", "Capture now that White's knight can't easily take without allowing ...b5."),
                ply("a4", "White stops ...b5."),
                ply("Bf5", "Develop the light-squared bishop outside the pawn chain!")
            )
        ),
        OpeningLesson(
            id = "op_london_system",
            eco = "D02",
            name = "London System",
            variation = "Pyramid Setup",
            category = OpeningCategory.CLOSED_1D4,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Ultra-reliable universal system with a rock-solid d4–e3–c3 triangle and active dark-squared bishop.",
            moves = listOf(
                ply("d4", "Claim central ground."),
                ply("d5", "Black answers d5."),
                ply("Bf4", "Bring the dark-squared bishop outside before playing e3."),
                ply("Nf6", "Black develops."),
                ply("e3", "Lock in the dark-squared pawn support."),
                ply("e6", "Black reinforces d5."),
                ply("Nd2", "Support e4 and keep the c-pawn free to bolster d4."),
                ply("c5", "Black challenges d4."),
                ply("c3", "Complete the indestructible London pawn pyramid."),
                ply("Nc6", "Black develops."),
                ply("Ngf3", "Finish kingside development with sights on e5.")
            )
        ),
        OpeningLesson(
            id = "op_catalan_opening",
            eco = "E04",
            name = "Catalan Opening",
            variation = "Open Catalan",
            category = OpeningCategory.CLOSED_1D4,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.ADVANCED,
            summary = "Combine Queen's Gambit central control with a crushing fianchettoed g2 bishop.",
            moves = listOf(
                ply("d4", "Take the center."),
                ply("Nf6", "Black develops."),
                ply("c4", "Gain queenside space."),
                ply("e6", "Black prepares d5."),
                ply("g3", "Prepare the Catalan bishop on g2."),
                ply("d5", "Black occupies the center."),
                ply("Bg2", "Exert long-term pressure across the h1–a8 diagonal."),
                ply("dxc4", "Black opens the Catalan."),
                ply("Nf3", "Develop and castle—c4 will be recovered with huge initiative."),
                ply("Be7", "Black prepares castling."),
                ply("O-O", "King safety first while dominating the dark and light squares.")
            )
        ),
        OpeningLesson(
            id = "op_trompowsky_attack",
            eco = "A45",
            name = "Trompowsky Attack",
            variation = "Immediate 2.Bg5",
            category = OpeningCategory.CLOSED_1D4,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Sidestep Indian defenses on move 2 by immediately threatening to damage Black's kingside.",
            moves = listOf(
                ply("d4", "Open with the queen's pawn."),
                ply("Nf6", "Black plays an Indian move."),
                ply("Bg5", "Immediately question the f6 knight!"),
                ply("Ne4", "Black's sharpest counterattack on the bishop."),
                ply("Bf4", "Step back smoothly while keeping an eye on c7."),
                ply("d5", "Black claims central space."),
                ply("e3", "Solidify d4 and prepare Bd3."),
                ply("c5", "Black attacks the center."),
                ply("Bd3", "Challenge the advanced e4 knight with active development.")
            )
        ),

        // === INDIAN DEFENSES (1.d4 Nf6) ===
        OpeningLesson(
            id = "op_kings_indian_classical",
            eco = "E90",
            name = "King's Indian Defense",
            variation = "Classical Attack",
            category = OpeningCategory.INDIAN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Dynamic counterattacking setup leading to explosive ...e5 and kingside pawn storms.",
            moves = listOf(
                ply("d4", "White opens d4."),
                ply("Nf6", "Control e4 flexibly."),
                ply("c4", "White claims more space."),
                ply("g6", "Prepare the signature dark-squared fianchetto."),
                ply("Nc3", "White develops."),
                ply("Bg7", "Put the bishop on the powerful h8–a1 diagonal."),
                ply("e4", "White builds a huge pawn center."),
                ply("d6", "Stop e5 and prepare to strike back with ...e5."),
                ply("Nf3", "White develops."),
                ply("O-O", "Castle swiftly."),
                ply("Be2", "White prepares O-O."),
                ply("e5", "Challenge White's center and launch King's Indian counterplay!")
            )
        ),
        OpeningLesson(
            id = "op_nimzo_indian",
            eco = "E20",
            name = "Nimzo-Indian Defense",
            variation = "Rubinstein Setup",
            category = OpeningCategory.INDIAN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.ADVANCED,
            summary = "Masterpiece of hypermodern strategy: pin Nc3 to control e4 and fracture White's structure.",
            moves = listOf(
                ply("d4", "White plays d4."),
                ply("Nf6", "Prevent e4."),
                ply("c4", "White expands."),
                ply("e6", "Open the f8 bishop."),
                ply("Nc3", "White prepares e4."),
                ply("Bb4", "Pin the knight so e4 remains firmly under Black's control!"),
                ply("e3", "White enters the solid Rubinstein line."),
                ply("O-O", "Castle immediately for flexibility."),
                ply("Bd3", "White develops."),
                ply("d5", "Stake a strong claim in the center.")
            )
        ),
        OpeningLesson(
            id = "op_grunfeld_exchange",
            eco = "D85",
            name = "Grünfeld Defense",
            variation = "Exchange Variation",
            category = OpeningCategory.INDIAN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.ADVANCED,
            summary = "Let White build a towering pawn center, then demolish it with ...Bg7 and ...c5.",
            moves = listOf(
                ply("d4", "White opens d4."),
                ply("Nf6", "Develop toward the center."),
                ply("c4", "White expands."),
                ply("g6", "Prepare the g7 fianchetto."),
                ply("Nc3", "White develops."),
                ply("d5", "The Grünfeld strike—attack c4 and invite White to take!"),
                ply("cxd5", "White exchanges."),
                ply("Nxd5", "Recapture actively."),
                ply("e4", "White grabs the massive center."),
                ply("Nxc3", "Trade on c3 to make d4 a target."),
                ply("bxc3", "White recaptures."),
                ply("Bg7", "Aim the bishop straight down the diagonal at d4 and c3.")
            )
        ),
        OpeningLesson(
            id = "op_benko_gambit",
            eco = "A57",
            name = "Benko Gambit",
            variation = "Queenside Pressure",
            category = OpeningCategory.GAMBIT,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.ADVANCED,
            summary = "Sacrifice the b5 pawn for long-term domination of the open a- and b-files.",
            moves = listOf(
                ply("d4", "White opens d4."),
                ply("Nf6", "Develop."),
                ply("c4", "White expands."),
                ply("c5", "Challenge d4 with the Benoni move."),
                ply("d5", "White gains space."),
                ply("b5", "Launch the Benko Gambit to pry open the queenside files!"),
                ply("cxb5", "White accepts."),
                ply("a6", "Undermine White's queenside pawns immediately."),
                ply("bxa6", "White takes again."),
                ply("Bxa6", "Win the open diagonal and prepare ...g6, ...Bg7, and ...Rb8.")
            )
        ),
        OpeningLesson(
            id = "op_dutch_leningrad",
            eco = "A87",
            name = "Dutch Defense",
            variation = "Leningrad System",
            category = OpeningCategory.INDIAN,
            side = PieceColor.BLACK,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Combines 1...f5 control of e4 with a King's Indian fianchetto for fierce counterplay.",
            moves = listOf(
                ply("d4", "White plays d4."),
                ply("f5", "Seize control of e4 asymmetrically."),
                ply("g3", "White prepares a fianchetto."),
                ply("Nf6", "Develop and guard e4."),
                ply("Bg2", "White's bishop eyes the center."),
                ply("g6", "Enter the Leningrad setup."),
                ply("Nf3", "White develops."),
                ply("Bg7", "Complete the fianchetto."),
                ply("O-O", "White castles."),
                ply("O-O", "Castle quickly and prepare ...d6 and ...e5.")
            )
        ),

        // === FLANK OPENINGS ===
        OpeningLesson(
            id = "op_english_reversed_sicilian",
            eco = "A22",
            name = "English Opening",
            variation = "Reversed Sicilian",
            category = OpeningCategory.FLANK,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Play a Sicilian Defense with an extra tempo, dominating the d5 square from afar.",
            moves = listOf(
                ply("c4", "Control d5 from the flank and keep central options wide open."),
                ply("e5", "Black grabs space on e5."),
                ply("Nc3", "Strengthen the grip on d5 and e4."),
                ply("Nf6", "Black develops."),
                ply("g3", "Prepare the powerful g2 fianchetto."),
                ply("d5", "Black opens the center."),
                ply("cxd5", "Trade flank pawn for center pawn."),
                ply("Nxd5", "Black recaptures."),
                ply("Bg2", "Unleash the bishop along the long light-squared diagonal.")
            )
        ),
        OpeningLesson(
            id = "op_reti_opening",
            eco = "A09",
            name = "Réti Opening",
            variation = "Hypermodern Advance",
            category = OpeningCategory.FLANK,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.INTERMEDIATE,
            summary = "Flexible hypermodern weapon that pressures Black's center with pieces before committing pawns.",
            moves = listOf(
                ply("Nf3", "Develop first and keep every central structure open."),
                ply("d5", "Black stakes out the center."),
                ply("c4", "Immediately question Black's d5 pawn from the side."),
                ply("d4", "Black pushes forward for space."),
                ply("b4", "Expand on the queenside and prepare Bb2."),
                ply("f6", "Black prepares ...e5."),
                ply("e3", "Strike at the tip of Black's pawn chain on d4."),
                ply("e5", "Black reinforces d4."),
                ply("c5", "Fix space on the queenside and open Bc4 ideas.")
            )
        ),
        OpeningLesson(
            id = "op_nimzo_larsen",
            eco = "A01",
            name = "Nimzo-Larsen Attack",
            variation = "Modern 1.b3",
            category = OpeningCategory.FLANK,
            side = PieceColor.WHITE,
            difficulty = OpeningDifficulty.BEGINNER,
            summary = "Creative flank opening aiming the dark-squared bishop straight at e5 and Black's kingside.",
            moves = listOf(
                ply("b3", "Prepare to place the dark-squared bishop on the a1–h8 highway."),
                ply("e5", "Black occupies the center."),
                ply("Bb2", "Attack e5 immediately from long range."),
                ply("Nc6", "Black defends e5."),
                ply("e3", "Open the f1 bishop and control d4."),
                ply("Nf6", "Black develops."),
                ply("Bb5", "Pin the defender of e5 for immediate tactical pressure."),
                ply("Bd6", "Black bolsters e5."),
                ply("Na3", "Head for c4 to target the d6 bishop and e5 square.")
            )
        )
    )

    fun findById(id: String): OpeningLesson? = all.firstOrNull { it.id == id }
}
