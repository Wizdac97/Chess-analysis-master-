package com.offlinechess.review.training

/**
 * Tiers 1–3 (600–1599 Elo): 33 verified tactical puzzles covering fundamental mates,
 * forks, pins, skewers, discovered attacks, and classic two-move combinations.
 */
internal object PuzzlesLibraryBasic {

    val puzzles: List<ChessPuzzle> = listOf(
        // TIER 1: BEGINNER (600–999 Elo)
        ChessPuzzle(
            id = "pz_0600_back_rank_rook",
            title = "Classic Back-Rank Mate",
            elo = 600,
            theme = PuzzleTheme.MATE,
            fen = "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1",
            solutionSan = listOf("Re8#"),
            explanation = "Black's own pawns trap the king on g8—deliver immediate back-rank mate with Re8#."
        ),
        ChessPuzzle(
            id = "pz_0635_battery_mate",
            title = "Queen & Bishop Battery",
            elo = 635,
            theme = PuzzleTheme.MATE,
            fen = "5rk1/5ppp/8/8/8/6Q1/1B3PPP/6K1 w - - 0 1",
            solutionSan = listOf("Qxg7#"),
            explanation = "The bishop on b2 backs up the queen along the long diagonal for an instant mate on g7."
        ),
        ChessPuzzle(
            id = "pz_0670_black_back_rank",
            title = "Black Back-Rank Strike",
            elo = 670,
            theme = PuzzleTheme.MATE,
            fen = "6k1/5ppp/8/8/8/8/2r2PPP/6K1 b - - 0 1",
            solutionSan = listOf("Rc1#"),
            explanation = "White forgot to create luft—slide the rook to the first rank for checkmate."
        ),
        ChessPuzzle(
            id = "pz_0705_scholars_mate",
            title = "Scholar's Mate Finish",
            elo = 705,
            theme = PuzzleTheme.MATE,
            fen = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4",
            solutionSan = listOf("Qxf7#"),
            explanation = "The f7 pawn is defended only by the king; the c4 bishop supports Qxf7#."
        ),
        ChessPuzzle(
            id = "pz_0740_edge_rook_mate",
            title = "Opposition Rook Mate",
            elo = 740,
            theme = PuzzleTheme.MATE,
            fen = "4k3/8/4K3/8/8/8/8/R7 w - - 0 1",
            solutionSan = listOf("Ra8#"),
            explanation = "Your king holds direct opposition, cutting off all escape squares on the 7th rank."
        ),
        ChessPuzzle(
            id = "pz_0780_queen_kiss",
            title = "Supported Queen Mate",
            elo = 780,
            theme = PuzzleTheme.MATE,
            fen = "4r2k/7p/5KQ1/8/8/8/8/8 w - - 0 1",
            solutionSan = listOf("Qg7#"),
            explanation = "Supported by the king on f6, Qg7# leaves the cornered Black king zero escapes."
        ),
        ChessPuzzle(
            id = "pz_0820_royal_knight_fork",
            title = "Royal Knight Fork",
            elo = 820,
            theme = PuzzleTheme.FORK,
            fen = "r3k3/ppp2ppp/8/3N4/8/8/PPP2PPP/4K3 w - - 0 1",
            solutionSan = listOf("Nxc7+", "Kd7", "Nxa8"),
            explanation = "Nxc7+ checks the king and simultaneously attacks the rook on a8."
        ),
        ChessPuzzle(
            id = "pz_0860_queen_double_attack",
            title = "Queen Check & Win",
            elo = 860,
            theme = PuzzleTheme.FORK,
            fen = "4k3/5ppp/8/8/1r6/8/5PPP/3Q2K1 w - - 0 1",
            solutionSan = listOf("Qe1+", "Kd7", "Qxb4"),
            explanation = "Qe1+ delivers check along the e-file while lining up diagonally against the undefended rook on b4."
        ),
        ChessPuzzle(
            id = "pz_0900_arabian_mate",
            title = "Arabian Mate",
            elo = 900,
            theme = PuzzleTheme.MATE,
            fen = "7k/8/5N2/8/8/8/8/6RK w - - 0 1",
            solutionSan = listOf("Rg8#"),
            explanation = "Rook and knight work in harmony: the knight covers h7 and guards g8 for Arabian Mate."
        ),
        ChessPuzzle(
            id = "pz_0940_smothered_mate",
            title = "Corner Smothered Mate",
            elo = 940,
            theme = PuzzleTheme.MATE,
            fen = "6rk/6pp/8/6N1/8/8/5PPP/6K1 w - - 0 1",
            solutionSan = listOf("Nf7#"),
            explanation = "Black's king is boxed in by its own pieces—the knight leaps to f7 for a pure smothered mate."
        ),
        ChessPuzzle(
            id = "pz_0980_black_knight_fork",
            title = "Black's c2 Fork",
            elo = 980,
            theme = PuzzleTheme.FORK,
            fen = "4k3/ppp2ppp/8/8/3n4/8/PPP2PPP/R3K2R b KQ - 0 1",
            solutionSan = listOf("Nxc2+", "Kd2", "Nxa1"),
            explanation = "Nxc2+ forks White's king and rook on a1, winning a clean rook."
        ),

        // TIER 2: CLUB NOVICE (1000–1299 Elo)
        ChessPuzzle(
            id = "pz_1015_rook_skewer",
            title = "Rook Skewer on the Rank",
            elo = 1015,
            theme = PuzzleTheme.PIN_SKEWER,
            fen = "8/3k2q1/8/8/8/8/8/R6K w - - 0 1",
            solutionSan = listOf("Ra7+", "Ke6", "Rxg7"),
            explanation = "Ra7+ skewers Black's king and queen along the 7th rank, winning the queen next move."
        ),
        ChessPuzzle(
            id = "pz_1045_bishop_skewer",
            title = "Diagonal Royal Skewer",
            elo = 1045,
            theme = PuzzleTheme.PIN_SKEWER,
            fen = "5r2/4k3/8/8/8/8/1B6/6K1 w - - 0 1",
            solutionSan = listOf("Ba3+", "Ke8", "Bxf8"),
            explanation = "Ba3+ checks the king and skewers the rook behind it on f8."
        ),
        ChessPuzzle(
            id = "pz_1075_two_rooks_ladder",
            title = "Back-Rank Two-Step",
            elo = 1075,
            theme = PuzzleTheme.MATE,
            fen = "3r2k1/5ppp/8/8/8/8/4RPPP/4R1K1 w - - 0 1",
            solutionSan = listOf("Re8+", "Rxe8", "Rxe8#"),
            explanation = "Double rooks overpower the single back-rank defender: trade on e8 and mate."
        ),
        ChessPuzzle(
            id = "pz_1105_pin_to_queen",
            title = "Absolute Pin Win",
            elo = 1105,
            theme = PuzzleTheme.PIN_SKEWER,
            fen = "4k3/4q3/8/8/8/6B1/6PP/R5K1 w - - 0 1",
            solutionSan = listOf("Re1", "Qxe1+", "Bxe1"),
            explanation = "Re1 pins Black's queen directly to the king on the e-file while backed by the g3 bishop."
        ),
        ChessPuzzle(
            id = "pz_1135_family_fork",
            title = "Royal Fork on e7",
            elo = 1135,
            theme = PuzzleTheme.FORK,
            fen = "2q3k1/5ppp/8/5N2/8/8/5PPP/6K1 w - - 0 1",
            solutionSan = listOf("Ne7+", "Kf8", "Nxc8"),
            explanation = "Ne7+ forks Black's king on g8 and queen on c8, winning the queen cleanly."
        ),
        ChessPuzzle(
            id = "pz_1165_queen_sac_backrank",
            title = "Decoy Rook Sacrifice",
            elo = 1165,
            theme = PuzzleTheme.SACRIFICE,
            fen = "3r2k1/5ppp/8/8/8/5Q2/5PPP/4R1K1 w - - 0 1",
            solutionSan = listOf("Re8+", "Rxe8", "Qxf7+", "Kh8", "Qxe8#"),
            explanation = "Deflect the rook with Re8+! After Rxe8, Qxf7+ forces Kh8 and Qxe8# finishes the back-rank mate."
        ),
        ChessPuzzle(
            id = "pz_1195_discovered_check_win",
            title = "Discovered Check",
            elo = 1195,
            theme = PuzzleTheme.DISCOVERED,
            fen = "4k3/4q3/8/8/4B3/8/8/4R1K1 w - - 0 1",
            solutionSan = listOf("Bc6+", "Kf8", "Rxe7"),
            explanation = "Move the bishop with check (Bc6+) to unleash the rook on e1 against Black's undefended queen."
        ),
        ChessPuzzle(
            id = "pz_1220_pawn_fork",
            title = "Central Pawn Fork",
            elo = 1220,
            theme = PuzzleTheme.FORK,
            fen = "6k1/5ppp/8/2b1n3/8/2PP4/5PPP/6K1 w - - 0 1",
            solutionSan = listOf("d4", "Bd6", "dxe5"),
            explanation = "Supported by c3, the central thrust d4 forks Black's bishop and knight, winning a full minor piece."
        ),
        ChessPuzzle(
            id = "pz_1245_opera_mate",
            title = "Opera Mate",
            elo = 1245,
            theme = PuzzleTheme.MATE,
            fen = "4kb2/5p2/8/6B1/8/8/8/3R2K1 w - - 0 1",
            solutionSan = listOf("Rd8#"),
            explanation = "The classic Opera Mate: the bishop on g5 covers e7 and defends d8 along the open diagonal while f8 and f7 hem in the king."
        ),
        ChessPuzzle(
            id = "pz_1270_hook_mate",
            title = "Anastasia's Mate",
            elo = 1270,
            theme = PuzzleTheme.MATE,
            fen = "5r1k/4N1pp/8/8/8/7R/5PPP/3Q2K1 w - - 0 1",
            solutionSan = listOf("Rxh7+", "Kxh7", "Qh5#"),
            explanation = "Sacrifice the rook with Rxh7+ to drag the king onto the h-file, then deliver Anastasia's Mate with Qh5#."
        ),
        ChessPuzzle(
            id = "pz_1295_black_mate_in_two",
            title = "Back-Rank Double Rook",
            elo = 1295,
            theme = PuzzleTheme.MATE,
            fen = "4r1k1/5ppp/8/8/8/8/4rPPP/3RR1K1 b - - 0 1",
            solutionSan = listOf("Rxe1+", "Rxe1", "Rxe1#"),
            explanation = "Black's doubled rooks overwhelm the back rank: trade on e1 with check and mate on the follow-up."
        ),

        // TIER 3: INTERMEDIATE (1300–1599 Elo)
        ChessPuzzle(
            id = "pz_1320_removing_defender",
            title = "Discovered Queen Win",
            elo = 1320,
            theme = PuzzleTheme.DISCOVERED,
            fen = "6k1/5ppp/8/3q4/8/3B4/5PPP/3Q2K1 w - - 0 1",
            solutionSan = listOf("Bxh7+", "Kxh7", "Qxd5"),
            explanation = "Bxh7+ wins a pawn with check while uncovering the queen on d1 to capture Black's undefended queen on d5."
        ),
        ChessPuzzle(
            id = "pz_1350_smothered_setup",
            title = "Philidor's Legacy",
            elo = 1350,
            theme = PuzzleTheme.SACRIFICE,
            fen = "5r1k/6pp/7N/8/8/1Q6/5PPP/6K1 w - - 0 1",
            solutionSan = listOf("Qg8+", "Rxg8", "Nf7#"),
            explanation = "Sacrifice the queen on g8 (guarded by the knight on h6) to force Rxg8, sealing the king in for Nf7#!"
        ),
        ChessPuzzle(
            id = "pz_1380_pin_and_win",
            title = "Exploiting the Pin",
            elo = 1380,
            theme = PuzzleTheme.PIN_SKEWER,
            fen = "6k1/6pp/4q3/8/8/1P6/5PPP/4RBK1 w - - 0 1",
            solutionSan = listOf("Bc4", "Qxc4", "bxc4"),
            explanation = "Bc4 pins the Black queen directly to the king on g8—defended by the b3 pawn, Black must surrender the queen."
        ),
        ChessPuzzle(
            id = "pz_1405_dovetail_mate",
            title = "Boden's Mate",
            elo = 1405,
            theme = PuzzleTheme.SACRIFICE,
            fen = "2kr4/pp1n1ppp/2p5/8/5B2/2Q5/PPP2PPP/2KR1B1R w - - 0 1",
            solutionSan = listOf("Qxc6+", "bxc6", "Ba6#"),
            explanation = "Sacrifice the queen on c6 to rip open the a6–c8 diagonal, then criss-cross the two bishops with Ba6#."
        ),
        ChessPuzzle(
            id = "pz_1435_knight_fork_deflection",
            title = "Decoy into Royal Fork",
            elo = 1435,
            theme = PuzzleTheme.DEFLECTION,
            fen = "5rk1/ppq3pp/8/8/3N4/8/PP4PP/5RK1 w - - 0 1",
            solutionSan = listOf("Rxf8+", "Kxf8", "Ne6+", "Ke7", "Nxc7"),
            explanation = "Trade rooks on f8 to lure the Black king onto the exact fork square, then spring Ne6+ winning the queen."
        ),
        ChessPuzzle(
            id = "pz_1465_windmill_starter",
            title = "Réti's Double-Check Mate",
            elo = 1465,
            theme = PuzzleTheme.SACRIFICE,
            fen = "r1b1kb1r/ppp2ppp/8/8/4n3/3Q4/PPPB1PPP/2KR3R w - - 0 1",
            solutionSan = listOf("Qd8+", "Kxd8", "Bg5+", "Ke8", "Rd8#"),
            explanation = "Réti's immortal tactic: sacrifice the queen with Qd8+! Kxd8 is forced, unleashing the lethal double check Bg5+ and Rd8#."
        ),
        ChessPuzzle(
            id = "pz_1490_black_fork_tactic",
            title = "Black's Smothered Finish",
            elo = 1490,
            theme = PuzzleTheme.SACRIFICE,
            fen = "6k1/5ppp/1q6/8/8/7n/6PP/5R1K b - - 0 1",
            solutionSan = listOf("Qg1+", "Rxg1", "Nf2#"),
            explanation = "Sacrifice the queen on g1—protected by the knight on h3—to force Rxg1 and seal White's king for Nf2#."
        ),
        ChessPuzzle(
            id = "pz_1515_overloaded_queen",
            title = "Overloaded Defender",
            elo = 1515,
            theme = PuzzleTheme.DEFLECTION,
            fen = "3r2k1/3q1ppp/8/8/8/8/2Q2PPP/3RR1K1 w - - 0 1",
            solutionSan = listOf("Rxd7", "Rxd7", "Re8#"),
            explanation = "Black's rook on d8 is overloaded defending both the queen and the back rank: Rxd7 wins, as Rxd7 allows Re8#."
        ),
        ChessPuzzle(
            id = "pz_1540_pawn_breakthrough",
            title = "Three-Pawn Breakthrough",
            elo = 1540,
            theme = PuzzleTheme.ENDGAME,
            fen = "8/ppp5/8/PPP5/8/8/8/4K2k w - - 0 1",
            solutionSan = listOf("b6", "axb6", "c6", "bxc6", "a6"),
            explanation = "The classic endgame pawn breakthrough: sacrifice the middle pawn (b6!) and then c6! to create an unstoppable passed pawn."
        ),
        ChessPuzzle(
            id = "pz_1565_arabian_combo",
            title = "First-Rank Queen Skewer",
            elo = 1565,
            theme = PuzzleTheme.PIN_SKEWER,
            fen = "r5k1/5ppp/8/8/8/8/5PPP/2K3Q1 b - - 0 1",
            solutionSan = listOf("Ra1+", "Kd2", "Rxg1"),
            explanation = "Ra1+ checks White's king and skewers the undefended queen on g1 along the first rank."
        ),
        ChessPuzzle(
            id = "pz_1590_knight_clearance_mate",
            title = "Queen Sacrifice on h7",
            elo = 1590,
            theme = PuzzleTheme.SACRIFICE,
            fen = "5r1k/4p1pp/8/5P1Q/2B5/4R3/5PPP/6K1 w - - 0 1",
            solutionSan = listOf("Qxh7+", "Kxh7", "Rh3#"),
            explanation = "Sacrifice the queen on h7 to drag the king onto the open h-file, where Rh3# finishes the mate."
        )
    )
}
