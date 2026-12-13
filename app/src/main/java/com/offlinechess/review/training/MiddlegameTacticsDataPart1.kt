package com.offlinechess.review.training

internal object MiddlegameTacticsDataPart1 {

    val motifs: List<TacticMotifGroup> = listOf(
        // 1. FORK & DOUBLE ATTACK
        TacticMotifGroup(
            id = "motif_fork",
            name = "Fork & Double Attack",
            category = TacticCategory.DIRECT_ATTACKS,
            tagline = "Attack two enemy targets at once so the opponent can only rescue one.",
            guideOverview = "A fork uses a single piece—most famously a knight, queen, or pawn—to strike two undefended or higher-value targets simultaneously, forcing material gain or checkmate.",
            recognitionSignals = listOf(
                "Enemy king and queen (or rook) stand on the same colored squares within a knight's leap.",
                "Two loose enemy pieces sit on open ranks, files, or diagonals accessible by a queen check.",
                "Two enemy minor pieces sit side-by-side on the 4th or 5th rank vulnerable to a supported pawn thrust."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_fork_1",
                    motifId = "motif_fork",
                    title = "Royal Knight Fork on e7",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "2q2rk1/5ppp/8/5N2/8/8/5PPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Ne7+", "Kh8", "Nxc8"),
                    signalHint = "Black's king on g8 and queen on c8 both stand on dark squares within one jump of e7.",
                    takeaway = "Ne7+ delivers a classic royal fork, checking the king while winning the queen on c8."
                ),
                MiddlegameTacticDrill(
                    id = "mt_fork_2",
                    motifId = "motif_fork",
                    title = "Queen Check & Loose Rook",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "6k1/5pp1/7p/8/r7/8/2Q2PPP/6K1 w - - 0 1",
                    solutionSan = listOf("Qc8+", "Kh7", "Qc2+", "Kg8", "Qxa4"),
                    signalHint = "The Black rook on a4 is completely undefended—use a two-step queen check to fork king and rook!",
                    takeaway = "Qc8+ drives the king to h7, lining up the geometric diagonal-and-file fork Qc2+ winning the a4 rook."
                ),
                MiddlegameTacticDrill(
                    id = "mt_fork_3",
                    motifId = "motif_fork",
                    title = "Central Pawn Fork",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "r4rk1/ppp2ppp/8/2b1n3/8/2PP4/PP3PPP/R4RK1 w - - 0 1",
                    solutionSan = listOf("d4", "Bd6", "dxe5"),
                    signalHint = "Black's bishop on c5 and knight on e5 sit side-by-side on the 5th rank, undefended by pawns.",
                    takeaway = "Supported by c3, the central thrust d4 forks both minor pieces and wins a clean piece."
                ),
                MiddlegameTacticDrill(
                    id = "mt_fork_4",
                    motifId = "motif_fork",
                    title = "Black's Sacrificial Decoy Fork",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "5rk1/pp4pp/8/8/6n1/4Q3/PP4PP/5RK1 b - - 0 1",
                    solutionSan = listOf("Rxf1+", "Kxf1", "Nxe3+"),
                    signalHint = "White's king on g1 is one square away from a knight fork with White's queen on e3—lure the king to f1 first!",
                    takeaway = "Rxf1+ forces Kxf1, walking directly into the knight fork Nxe3+ winning White's queen."
                )
            )
        ),

        // 2. PIN (ABSOLUTE & RELATIVE)
        TacticMotifGroup(
            id = "motif_pin",
            name = "Pin (Absolute & Relative)",
            category = TacticCategory.DIRECT_ATTACKS,
            tagline = "Immobilize an enemy defender aligned in front of their king or queen, then pile on attackers.",
            guideOverview = "An absolute pin freezes a piece in front of its king so it legally cannot move; a relative pin freezes it in front of a queen or rook. Once pinned, attack the piece with pawns or minor pieces.",
            recognitionSignals = listOf(
                "An enemy minor piece or rook sits on the same file, rank, or diagonal as their king or queen.",
                "A pinned piece is currently guarding a second target—making that defender an illusion!",
                "You can attack a pinned piece with a lower-value pawn or knight."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_pin_1",
                    motifId = "motif_pin",
                    title = "Absolute File Pin",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "4k3/pp2q1pp/8/8/8/2B5/PP3PPP/3R2K1 w - - 0 1",
                    solutionSan = listOf("Re1", "Qxe1+", "Bxe1"),
                    signalHint = "Black's king and queen are both sitting on the open e-file, and your c3 bishop covers e1.",
                    takeaway = "Re1 creates a fatal absolute pin on the e-file; Black has no choice but to surrender the queen for the rook."
                ),
                MiddlegameTacticDrill(
                    id = "mt_pin_2",
                    motifId = "motif_pin",
                    title = "Attacking the Pinned Knight",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "4k3/pp3ppp/4n3/8/3P4/8/PP3PPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("d5", "Kd7", "dxe6+"),
                    signalHint = "Black's knight on e6 is already in an absolute pin against the e8 king—attack it with a pawn!",
                    takeaway = "Put pressure on the pinned piece: d5 attacks the immobilized knight with a low-value pawn, winning a full piece."
                ),
                MiddlegameTacticDrill(
                    id = "mt_pin_3",
                    motifId = "motif_pin",
                    title = "Diagonal Pin Wins the Queen",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "6k1/p4ppp/1p1b4/8/8/8/PP3QPP/5RK1 b - - 0 1",
                    solutionSan = listOf("Bc5", "Qxc5", "bxc5"),
                    signalHint = "White's queen on f2 and king on g1 share the open a7–g1 diagonal, and your b6 pawn guards c5.",
                    takeaway = "Bc5 delivers a lethal absolute pin along the diagonal; defended by the b6 pawn, Black wins White's queen cleanly."
                ),
                MiddlegameTacticDrill(
                    id = "mt_pin_4",
                    motifId = "motif_pin",
                    title = "Cross-Pin Mate Threat",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "4rbk1/5p1p/5PpQ/8/8/8/5PPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Rxe8", "Kh8", "Qxf8#"),
                    signalHint = "Black's bishop on f8 is guarding against mate—if you pin it to the king along the 8th rank, it becomes paralyzed.",
                    takeaway = "Rxe8! pins the f8 bishop to the king so Qxf8# is completely unstoppable on the very next move."
                )
            )
        ),

        // 3. SKEWER (REVERSE PIN)
        TacticMotifGroup(
            id = "motif_skewer",
            name = "Skewer (Reverse Pin)",
            category = TacticCategory.DIRECT_ATTACKS,
            tagline = "Attack a high-value piece in front so when it steps aside, you capture the treasure behind it.",
            guideOverview = "A skewer is the mirror image of a pin: the more valuable piece (usually the king or queen) is attacked first and forced to move out of the line of fire, exposing a rook, queen, or bishop behind it.",
            recognitionSignals = listOf(
                "Enemy king stands in front of their queen or rook on the same rank, file, or diagonal.",
                "An enemy queen shields an undefended rook on an open file or diagonal.",
                "A forcing check can push the opponent's king onto the exact skewer line."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_skewer_1",
                    motifId = "motif_skewer",
                    title = "Seventh-Rank Rook Skewer",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "8/4k2r/1p3pp1/8/8/8/1P3PPP/R5K1 w - - 0 1",
                    solutionSan = listOf("Ra7+", "Ke6", "Rxh7"),
                    signalHint = "Black's king on e7 and rook on h7 both stand along the 7th rank.",
                    takeaway = "Ra7+ checks the king and skewers the rook behind it on h7, winning a full rook."
                ),
                MiddlegameTacticDrill(
                    id = "mt_skewer_2",
                    motifId = "motif_skewer",
                    title = "Bishop Diagonal Skewer",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "5r2/4k3/pp4pp/8/8/8/P4PPP/2B3K1 w - - 0 1",
                    solutionSan = listOf("Ba3+", "Kf7", "Bxf8"),
                    signalHint = "Black's king on e7 and rook on f8 share the a3–f8 dark-squared diagonal.",
                    takeaway = "Ba3+ skewers the king and rook along the diagonal, cleanly winning the rook on f8."
                ),
                MiddlegameTacticDrill(
                    id = "mt_skewer_3",
                    motifId = "motif_skewer",
                    title = "Queen-to-Rook Skewer",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "2r3k1/pp3ppp/4q3/8/8/3Q4/PP3PBP/3R2K1 w - - 0 1",
                    solutionSan = listOf("Bh3", "Qe8", "Bxc8"),
                    signalHint = "Black's queen on e6 and rook on c8 lie on the exact same c8–h3 diagonal, and your queen on d3 guards h3.",
                    takeaway = "Bh3! skewers Black's queen and rook along the c8–h3 diagonal, winning the exchange cleanly."
                ),
                MiddlegameTacticDrill(
                    id = "mt_skewer_4",
                    motifId = "motif_skewer",
                    title = "Two-Move Check into Skewer",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "3k4/1q3ppp/8/8/8/2B5/5PPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Ba5+", "Kd7", "Re7+", "Kc6", "Rxb7"),
                    signalHint = "Black's king is just one rank away from lining up with the queen on b7—force it onto the 7th rank with check!",
                    takeaway = "Ba5+ drives Black's king onto d7, setting up the crushing rank skewer Re7+ that wins Black's queen."
                )
            )
        ),

        // 4. DISCOVERED ATTACK & DOUBLE CHECK
        TacticMotifGroup(
            id = "motif_discovered",
            name = "Discovered Attack & Double Check",
            category = TacticCategory.DIRECT_ATTACKS,
            tagline = "Move one piece out of the way to unleash a hidden slider—and with double check, force the king to run.",
            guideOverview = "When your own piece masks a rook, bishop, or queen aimed at an enemy king or queen, moving the front piece with a threat creates two unstoppable threats at once. A double check can only be answered by moving the king.",
            recognitionSignals = listOf(
                "Your rook, bishop, or queen is lined up with the enemy king or queen through one of your own pieces.",
                "Moving the blocking piece gives check or attacks a second undefended piece simultaneously.",
                "Double check freezes every enemy defender because blocking or capturing one checker leaves the other active."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_disc_1",
                    motifId = "motif_discovered",
                    title = "Discovered Attack Wins the Queen",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "6k1/5ppp/8/3q4/8/3B4/5PPP/3Q2K1 w - - 0 1",
                    solutionSan = listOf("Bxh7+", "Kxh7", "Qxd5"),
                    signalHint = "Your queen on d1 stares straight at Black's undefended queen on d5 through your own d3 bishop.",
                    takeaway = "Bxh7+ wins a pawn with check while unmasking the d1 queen to capture Black's queen on d5."
                ),
                MiddlegameTacticDrill(
                    id = "mt_disc_2",
                    motifId = "motif_discovered",
                    title = "Unmasking the Rook with Check",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "4k3/4q2p/8/8/4B3/8/6PP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Bc6+", "Kf8", "Rxe7"),
                    signalHint = "Your e1 rook is aligned with Black's queen and king—move the e4 bishop with check!",
                    takeaway = "Bc6+ checks Black's king directly while unmasking the e1 rook on Black's queen, winning the queen cleanly."
                ),
                MiddlegameTacticDrill(
                    id = "mt_disc_3",
                    motifId = "motif_discovered",
                    title = "Reti's Double-Check Mate",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "r1b1kb1r/ppp2ppp/8/8/4n3/3Q4/PPPB1PPP/2KR3R w - - 0 1",
                    solutionSan = listOf("Qd8+", "Kxd8", "Bg5+", "Ke8", "Rd8#"),
                    signalHint = "Sacrifice the queen on d8 to align Black's king with your d1 rook—then unleash a lethal double check!",
                    takeaway = "Qd8+! Kxd8 sets up Bg5+!! (double check from both bishop and rook), forcing Ke8 and Rd8#."
                ),
                MiddlegameTacticDrill(
                    id = "mt_disc_4",
                    motifId = "motif_discovered",
                    title = "Double-Check Corridor Mate",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "3qkr2/3p1p2/4N3/8/8/8/5PPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Ng7#"),
                    signalHint = "Your rook on e1 is masked by the e6 knight right in front of Black's hemmed-in king—find the double-check mate!",
                    takeaway = "Ng7# is an unstoppable double checkmate: even though Black's queen and rook guard g7 or e7, a double check can only be met by moving the king."
                )
            )
        ),

        // 5. DEFLECTION & DECOY
        TacticMotifGroup(
            id = "motif_deflection",
            name = "Deflection & Decoy",
            category = TacticCategory.DISRUPTING_DEFENDERS,
            tagline = "Drag a crucial defender off its post—or lure an enemy piece onto a fatal square.",
            guideOverview = "Deflection forces an enemy defender to abandon an important square, rank, or piece. Decoy (attraction) lures the enemy king or queen onto a specific bad square where a fork, pin, or mate awaits.",
            recognitionSignals = listOf(
                "One enemy rook or queen is the sole guardian preventing mate or protecting a loose piece.",
                "A sacrifice can pull the opponent's king onto a fork, skewer, or discovered-check square.",
                "Your opponent's pieces look solidly defended, but only by one overworked piece."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_defl_1",
                    motifId = "motif_deflection",
                    title = "Deflecting the Queen Defender",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "3r2k1/5ppp/3q4/8/8/2Q5/5PPP/3R2K1 w - - 0 1",
                    solutionSan = listOf("Rxd6", "Rxd6", "Qc8+"),
                    signalHint = "Black's rook on d8 defends both the d6 queen and the c8 back-rank square!",
                    takeaway = "Rxd6! deflects Black's rook off the 8th rank; recapturing allows Qc8+ and back-rank mate."
                ),
                MiddlegameTacticDrill(
                    id = "mt_defl_2",
                    motifId = "motif_deflection",
                    title = "Decoy Rook Sacrifice into Fork",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "5rk1/ppq3pp/8/8/3N4/8/PP4PP/5RK1 w - - 0 1",
                    solutionSan = listOf("Rxf8+", "Kxf8", "Ne6+", "Ke7", "Nxc7"),
                    signalHint = "If Black's king stood on f8, your knight could fork it with the c7 queen on e6—lure the king there!",
                    takeaway = "Rxf8+ lures Black's king straight onto f8, where the decoy pays off immediately with the royal fork Ne6+."
                ),
                MiddlegameTacticDrill(
                    id = "mt_defl_3",
                    motifId = "motif_deflection",
                    title = "Deflecting the Back-Rank Queen",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "2r3k1/3q1ppp/8/8/8/2Q5/4RPPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Qxc8+", "Qxc8", "Re8+", "Qxe8", "Rxe8#"),
                    signalHint = "Both Black's rook and queen guard e8—sacrifice your queen to pull Black's queen away from e8!",
                    takeaway = "Qxc8+! forces Qxc8, deflecting the queen so White's doubled rooks break through on e8 with checkmate."
                ),
                MiddlegameTacticDrill(
                    id = "mt_defl_4",
                    motifId = "motif_deflection",
                    title = "Decoy Rook Off the e-File",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "4r1k1/6pp/8/3N4/8/5Q2/6PP/5RK1 w - - 0 1",
                    solutionSan = listOf("Qf8+", "Rxf8", "Ne7+", "Kh8", "Rxf8#"),
                    signalHint = "Ne7+ fails because Black's rook guards e7—can a dramatic queen sacrifice deflect the rook off the e-file?",
                    takeaway = "Qf8+!! forces Rxf8 (since Rf1 defends f8), leaving e7 unguarded for Ne7+ Kh8 and Rxf8#."
                )
            )
        ),

        // 6. OVERLOADING
        TacticMotifGroup(
            id = "motif_overloading",
            name = "Overloading",
            category = TacticCategory.DISRUPTING_DEFENDERS,
            tagline = "Punish a single enemy piece tasked with defending two vital jobs at the same time.",
            guideOverview = "An overloaded piece is stretched thin guarding two pieces, two mating squares, or a piece plus a back rank. Strike one of its responsibilities so it is forced to drop the other.",
            recognitionSignals = listOf(
                "One enemy queen, rook, or pawn is defending two separate targets simultaneously.",
                "A defender must stay on the back rank to stop mate while also protecting a forward piece.",
                "Capturing the defended target with a sacrifice forces the overloaded piece to abandon its other duty."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_over_1",
                    motifId = "motif_overloading",
                    title = "Overloaded Back-Rank Rook",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "3r2k1/3q1ppp/8/8/8/8/2Q2PPP/3RR1K1 w - - 0 1",
                    solutionSan = listOf("Rxd7", "Rxd7", "Re8#"),
                    signalHint = "Black's rook on d8 has two jobs: defending the d7 queen and preventing Re8#.",
                    takeaway = "Rxd7! exploits the overloaded rook—if Black recaptures with Rxd7, Re8# delivers instant checkmate."
                ),
                MiddlegameTacticDrill(
                    id = "mt_over_2",
                    motifId = "motif_overloading",
                    title = "Overloaded Queen on Two Targets",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "3r2k1/4qppp/8/2b5/2Q5/8/5PPP/3R2K1 w - - 0 1",
                    solutionSan = listOf("Rxd8+", "Qxd8", "Qxc5"),
                    signalHint = "Black's queen on e7 is overloaded defending both the d8 rook and the c5 bishop—and Qxc5 immediately allows ...Rxd1#!",
                    takeaway = "Rxd8+! forces Black's overloaded queen off the defense of c5, winning a clean bishop with Qxc5."
                ),
                MiddlegameTacticDrill(
                    id = "mt_over_3",
                    motifId = "motif_overloading",
                    title = "Overloaded f7 Pawn",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "5rk1/5pp1/4n1qp/8/8/3B4/5PPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Bxg6", "fxg6", "Rxe6"),
                    signalHint = "Black's f7 pawn is the sole defender of both the g6 queen and the e6 knight!",
                    takeaway = "Bxg6! overloads the f7 pawn—recapturing with fxg6 immediately drops the knight on e6 to Rxe6."
                ),
                MiddlegameTacticDrill(
                    id = "mt_over_4",
                    motifId = "motif_overloading",
                    title = "Black's Overloaded Queen Blow",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "3r2k1/5ppp/8/qN6/8/8/4QPPP/3R2K1 b - - 0 1",
                    solutionSan = listOf("Rxd1+", "Qxd1", "Qxb5"),
                    signalHint = "White's queen on e2 is overloaded defending both the d1 rook and the b5 knight.",
                    takeaway = "Rxd1+! forces Qxd1, dragging White's overloaded queen off the defense of b5 so Qxb5 wins a full knight."
                )
            )
        ),

        // 7. REMOVING THE DEFENDER
        TacticMotifGroup(
            id = "motif_remove_defender",
            name = "Removing the Defender",
            category = TacticCategory.DISRUPTING_DEFENDERS,
            tagline = "Eliminate the piece guarding a key square or target, then scoop up the now-unprotected prize.",
            guideOverview = "When an enemy piece or mating square has only a single guardian, trade off or capture that guardian first—often with tempo or check—so the target falls completely defenseless.",
            recognitionSignals = listOf(
                "An enemy piece or mating square (like h7 or g7) is protected by only one defender.",
                "You can capture that single defender cleanly or with a favorable sacrifice.",
                "After the trade, the opponent cannot recapture AND save the exposed target."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_remdef_1",
                    motifId = "motif_remove_defender",
                    title = "Eliminate the f6 Guardian",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "r2q1rk1/ppp2ppp/5n2/6BQ/8/3B4/PPP2PPP/R4RK1 w - - 0 1",
                    solutionSan = listOf("Bxf6", "Qxf6", "Qxh7#"),
                    signalHint = "Black's knight on f6 is the sole guardian preventing Qxh7#—eliminate it right away!",
                    takeaway = "Bxf6! removes the sole defender of h7; whether Black takes with the queen or pawn, Qxh7# is instant checkmate."
                ),
                MiddlegameTacticDrill(
                    id = "mt_remdef_2",
                    motifId = "motif_remove_defender",
                    title = "Trade the Rook's Bodyguard",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "5rk1/ppp2ppp/2n5/8/1r6/6P1/PPPQ1PBP/5RK1 w - - 0 1",
                    solutionSan = listOf("Bxc6", "bxc6", "Qxb4"),
                    signalHint = "Black's rook on b4 is protected solely by the knight on c6—remove that defender first!",
                    takeaway = "Bxc6! eliminates the knight guarding b4; recapturing with bxc6 drops the rook immediately to Qxb4."
                ),
                MiddlegameTacticDrill(
                    id = "mt_remdef_3",
                    motifId = "motif_remove_defender",
                    title = "Black Removes the Bishop Guard",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "4r1k1/ppp2ppp/8/8/1b2B3/2N5/PPP2PPP/1R4K1 b - - 0 1",
                    solutionSan = listOf("Bxc3", "bxc3", "Rxe4"),
                    signalHint = "White's bishop on e4 is defended only by the c3 knight—trade that defender off with your b4 bishop!",
                    takeaway = "Bxc3! removes the sole protector of e4, leaving White's bishop defenseless against Rxe4."
                ),
                MiddlegameTacticDrill(
                    id = "mt_remdef_4",
                    motifId = "motif_remove_defender",
                    title = "Sacrifice to Remove the g7 Shield",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "3q1rk1/ppp2ppp/3p1n2/8/6Q1/1P3R2/PBP3PP/7K w - - 0 1",
                    solutionSan = listOf("Rxf6", "Qxf6", "Bxf6"),
                    signalHint = "Black's g7 pawn is pinned to the king by your g4 queen—eliminate the f6 knight shielding g7!",
                    takeaway = "Rxf6!! removes the f6 defender; Black cannot play gxf6 because of the g-file pin, so Qxf6 Bxf6 wins the queen and threatens Qxg7#."
                )
            )
        ),

        // 8. INTERFERENCE
        TacticMotifGroup(
            id = "motif_interference",
            name = "Interference",
            category = TacticCategory.DISRUPTING_DEFENDERS,
            tagline = "Wedge a sacrificial piece between two enemy sliders to sever their defensive link.",
            guideOverview = "Interference places a piece directly on the line connecting two defending enemy pieces (such as a rook and queen, or two rooks). Whichever defender captures your piece blocks the other, letting your main threat crash through.",
            recognitionSignals = listOf(
                "Two enemy sliders (rooks, queen, or bishop) defend each other or a mating square along an open line.",
                "A single empty intersection square sits right between the defender and its target.",
                "Dropping a piece onto that intersection attacks one defender while cutting off the other."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_int_1",
                    motifId = "motif_interference",
                    title = "Novotny Rook Interference",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "7k/r6p/5P1Q/1b6/8/8/6PP/3RR1K1 w - - 0 1",
                    solutionSan = listOf("Rd7", "Rxd7", "Re8#"),
                    signalHint = "Black's a7 rook stops Qg7# and the b5 bishop stops Re8#—drop a rook onto their exact intersection square d7!",
                    takeaway = "Rd7!! is a textbook Novotny interference: Rxd7 blocks the bishop allowing Re8#, while Bxd7 blocks the rook allowing Qg7#."
                ),
                MiddlegameTacticDrill(
                    id = "mt_int_2",
                    motifId = "motif_interference",
                    title = "Knight Wedge Cuts Off the Rook",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "6k1/5ppp/1r2q3/5N2/8/B7/4RPPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Nd6", "Rxd6", "Rxe6"),
                    signalHint = "Black's b6 rook is protecting the e6 queen along the 6th rank—wedge your knight right between them!",
                    takeaway = "Nd6!! severs the rook's defense of e6: Qxd6 walks into Re8+ Qf8 Rxf8#, while Rxd6 leaves Black's queen hanging to Rxe6."
                ),
                MiddlegameTacticDrill(
                    id = "mt_int_3",
                    motifId = "motif_interference",
                    title = "Pawn Interference Breaks the Link",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "6k1/1b3ppp/8/8/3Pq3/5N2/5PPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("d5", "Bxd5", "Rxe4"),
                    signalHint = "Black's queen on e4 is tied to the e-file against Re8# and relies on the b7 bishop for support—block the diagonal!",
                    takeaway = "d5!! cuts off the b7 bishop: Qxd5 allows Re8#, moving off the e-file allows Re8#, and Bxd5 drops the queen to Rxe4."
                ),
                MiddlegameTacticDrill(
                    id = "mt_int_4",
                    motifId = "motif_interference",
                    title = "Black's Diagonal Interference",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "4r1k1/5ppp/5n2/3pQ3/8/8/1B3PPP/6K1 b - - 0 1",
                    solutionSan = listOf("d4", "Bxd4", "Rxe5"),
                    signalHint = "White's queen on e5 is pinned to defending e1 and relies on the b2 bishop—push your pawn onto the diagonal!",
                    takeaway = "d4!! severs the b2 bishop's defense of e5; Qxd4 allows Rxe1#, while Bxd4 hands White's queen straight to Rxe5."
                )
            )
        )
    )
}
