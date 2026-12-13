package com.offlinechess.review.training

/**
 * Tiers 4–6 (1600–2400 Elo): 33 verified advanced, expert, and master-level puzzles
 * featuring sacrifices, clearances, double checks, promotion studies, zugzwang, and
 * multi-move mating combinations.
 */
internal object PuzzlesLibraryMaster {

    val puzzles: List<ChessPuzzle> = listOf(
        // TIER 4: ADVANCED (1600–1899 Elo)
        ChessPuzzle(
            id = "pz_1615_back_rank_deflection_queen",
            title = "Queen Deflection",
            elo = 1615,
            theme = PuzzleTheme.DEFLECTION,
            fen = "3r2k1/5ppp/8/8/3q4/8/2Q2PPP/3R2K1 w - - 0 1",
            solutionSan = listOf("Rxd4", "Rxd4", "Qc8+", "Rd8", "Qxd8#"),
            explanation = "Black's rook on d8 is overloaded defending both the queen and the back rank: Rxd4 wins, since Rxd4 allows Qc8+ Rd8 Qxd8#."
        ),
        ChessPuzzle(
            id = "pz_1645_clearance_sacrifice",
            title = "Black's Back-Rank Deflection",
            elo = 1645,
            theme = PuzzleTheme.DEFLECTION,
            fen = "3r2k1/5ppp/8/8/3Q4/8/2q2PPP/3R2K1 b - - 0 1",
            solutionSan = listOf("Qxd1+", "Qxd1", "Rxd1#"),
            explanation = "Sacrifice the queen on d1 to remove the lone back-rank defender and force Qxd1, followed immediately by Rxd1#."
        ),
        ChessPuzzle(
            id = "pz_1675_promotion_fork",
            title = "Underpromotion Fork",
            elo = 1675,
            theme = PuzzleTheme.ENDGAME,
            fen = "8/2q1P1k1/8/8/8/8/5PPP/6K1 w - - 0 1",
            solutionSan = listOf("e8=N+", "Kf7", "Nxc7"),
            explanation = "Promoting to a queen misses the tactical knockout—underpromote to a knight (e8=N+!) to fork the king on g7 and queen on c7."
        ),
        ChessPuzzle(
            id = "pz_1700_morphy_opera_finish",
            title = "Morphy's Opera Finale",
            elo = 1700,
            theme = PuzzleTheme.SACRIFICE,
            fen = "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w k - 1 16",
            solutionSan = listOf("Qb8+", "Nxb8", "Rd8#"),
            explanation = "Paul Morphy's immortal 1858 finale: sacrifice the queen with Qb8+! After forced Nxb8, Rd8# completes the Opera Mate."
        ),
        ChessPuzzle(
            id = "pz_1730_greek_gift_finish",
            title = "Greek Gift Assault",
            elo = 1730,
            theme = PuzzleTheme.SACRIFICE,
            fen = "r1bq1rk1/ppp2ppp/2n5/3p2N1/3P4/3B4/PPP2PPP/R2Q1RK1 w - - 0 1",
            solutionSan = listOf("Bxh7+", "Kh8", "Qh5"),
            explanation = "Launch the classic Greek Gift sacrifice Bxh7+! After Kh8, Qh5 sets up an unstoppable discovered-check mating attack."
        ),
        ChessPuzzle(
            id = "pz_1760_arabian_rook_sac",
            title = "Interference Royal Fork",
            elo = 1760,
            theme = PuzzleTheme.FORK,
            fen = "4r1k1/5ppp/2q5/5N2/8/8/5PPP/3QR1K1 w - - 0 1",
            solutionSan = listOf("Ne7+", "Kf8", "Nxc6"),
            explanation = "Ne7+ forks king and queen while cutting off the e8 rook—Rxe7 would walk straight into Qd8+ and back-rank mate."
        ),
        ChessPuzzle(
            id = "pz_1790_discovered_rook_mate",
            title = "Back-Rank Discovery",
            elo = 1790,
            theme = PuzzleTheme.DISCOVERED,
            fen = "4r1k1/5ppp/8/4n3/8/8/4QPPP/6K1 b - - 0 1",
            solutionSan = listOf("Nf3+", "gxf3", "Rxe2"),
            explanation = "Nf3+ discovers an attack on White's queen while checking the king—Qxf3 is impossible because of Re1#, so White loses the queen."
        ),
        ChessPuzzle(
            id = "pz_1820_skewer_endgame",
            title = "Rook Sacrifice Endgame Study",
            elo = 1820,
            theme = PuzzleTheme.ENDGAME,
            fen = "8/1P4k1/8/8/8/5K2/1r6/7R w - - 0 1",
            solutionSan = listOf("Rh8", "Rxb7", "Rh7+", "Kf6", "Rxb7"),
            explanation = "Brilliant endgame geometry! Rh8! threatens b8=Q; Kxh8 allows b8=Q+ forking king and rook, while Rxb7 runs into the Rh7+ skewer."
        ),
        ChessPuzzle(
            id = "pz_1845_smothered_four_ply",
            title = "Full Philidor's Legacy",
            elo = 1845,
            theme = PuzzleTheme.SACRIFICE,
            fen = "4r2k/6pp/8/4N3/8/1Q6/5PPP/6K1 w - - 0 1",
            solutionSan = listOf("Nf7+", "Kg8", "Nh6+", "Kh8", "Qg8+", "Rxg8", "Nf7#"),
            explanation = "Execute the complete 4-move Philidor's Legacy: Nf7+ Kg8, double check Nh6+ Kh8, queen sacrifice Qg8+ Rxg8, and smothered mate Nf7#!"
        ),
        ChessPuzzle(
            id = "pz_1870_queen_trapped_tactic",
            title = "Overloaded Queen on f2",
            elo = 1870,
            theme = PuzzleTheme.DEFLECTION,
            fen = "6k1/5ppp/8/8/3b4/8/2q2PPP/3RQ1K1 b - - 0 1",
            solutionSan = listOf("Bxf2+", "Qxf2", "Qxd1+"),
            explanation = "Bxf2+ forks king and queen while overloading White's queen—capturing Qxf2 abandons the d1 rook to Qxd1+."
        ),
        ChessPuzzle(
            id = "pz_1895_mate_in_three_sac",
            title = "Damiano's Rook Sacrifice",
            elo = 1895,
            theme = PuzzleTheme.SACRIFICE,
            fen = "5rk1/5pp1/6P1/8/8/8/5PP1/3Q2KR w - - 0 1",
            solutionSan = listOf("Rh8+", "Kxh8", "Qh5+", "Kg8", "Qh7#"),
            explanation = "Damiano's classic sacrifice: toss the rook with Rh8+! to lure the king into the corner, then swing Qh5+ Kg8 and Qh7#."
        ),

        // TIER 5: EXPERT (1900–2199 Elo)
        ChessPuzzle(
            id = "pz_1920_arabian_decoy_mate",
            title = "Black's Damiano Sacrifice",
            elo = 1920,
            theme = PuzzleTheme.SACRIFICE,
            fen = "3q2kr/5pp1/8/8/8/6p1/5PP1/5RK1 b - - 0 1",
            solutionSan = listOf("Rh1+", "Kxh1", "Qh4+", "Kg1", "Qh2#"),
            explanation = "Mirroring Damiano's theme: sacrifice the rook on h1 to pull White's king onto the h-file, then strike with Qh4+ Kg1 and Qh2#."
        ),
        ChessPuzzle(
            id = "pz_1950_epaulette_mate",
            title = "Back-Rank Queen Capture",
            elo = 1950,
            theme = PuzzleTheme.DEFLECTION,
            fen = "2r3k1/5ppp/2q5/1Q6/8/8/5PPP/4R1K1 w - - 0 1",
            solutionSan = listOf("Qxc6", "Rxc6", "Re8#"),
            explanation = "Black's rook on c8 is tied down to back-rank duty: snap off the queen with Qxc6, because Rxc6 walks directly into Re8#."
        ),
        ChessPuzzle(
            id = "pz_1980_bishop_sac_h7_mate",
            title = "Queen Sacrifice on f7",
            elo = 1980,
            theme = PuzzleTheme.SACRIFICE,
            fen = "5rk1/5ppp/8/8/2B5/5Q2/5PPP/4R1K1 w - - 0 1",
            solutionSan = listOf("Qxf7+", "Rxf7", "Re8#"),
            explanation = "Qxf7+! leaves Black helpless: Kh8 allows Qxf8#, and Rxf7 abandons the back rank to Re8#."
        ),
        ChessPuzzle(
            id = "pz_2010_arabian_windmill",
            title = "Black's Boden's Mate",
            elo = 2010,
            theme = PuzzleTheme.SACRIFICE,
            fen = "2kr1b1r/ppp2ppp/2q5/5b2/8/2P5/PP1N1PPP/2KR4 b - - 0 1",
            solutionSan = listOf("Qxc3+", "bxc3", "Ba3#"),
            explanation = "Mirroring Boden's Mate: sacrifice the queen with Qxc3+ to clear the a3–c1 diagonal, then deliver checkmate with Ba3#."
        ),
        ChessPuzzle(
            id = "pz_2040_zugzwang_opposition",
            title = "Winning the Key Square",
            elo = 2040,
            theme = PuzzleTheme.ENDGAME,
            fen = "6k1/8/5KP1/8/8/8/8/8 w - - 0 1",
            solutionSan = listOf("g7", "Kh7", "Kf7"),
            explanation = "Moving the king allows ...Kg7 to draw. Only g7! forces Kh7, after which Kf7 claims the promotion square decisively."
        ),
        ChessPuzzle(
            id = "pz_2070_skewer_queen_promotion",
            title = "Back-Rank Underpromotion",
            elo = 2070,
            theme = PuzzleTheme.ENDGAME,
            fen = "6k1/5ppp/8/8/8/8/2Q1p1K1/8 b - - 0 1",
            solutionSan = listOf("e1=N+", "Kf2", "Nxc2"),
            explanation = "Queening with e1=Q runs straight into Qc8+ and back-rank mate! Only underpromoting to a knight (e1=N+!) stops mate and forks king and queen."
        ),
        ChessPuzzle(
            id = "pz_2085_rook_clearance_fork",
            title = "Skewer into Queen Win",
            elo = 2085,
            theme = PuzzleTheme.PIN_SKEWER,
            fen = "3k4/1q3ppp/8/8/8/2B5/5PPP/4R1K1 w - - 0 1",
            solutionSan = listOf("Ba5+", "Kd7", "Re7+", "Kc6", "Rxb7"),
            explanation = "Ba5+ drives Black's king onto the 7th rank where Re7+ skewers the king and queen along the rank, winning the queen."
        ),
        ChessPuzzle(
            id = "pz_2100_clearance_bishop_mate",
            title = "Légal's Mate",
            elo = 2100,
            theme = PuzzleTheme.SACRIFICE,
            fen = "r2qkbnr/ppp2ppp/2np4/4p3/2B1P1b1/2N2N2/PPPP1PPP/R1BQK2R w KQkq - 0 5",
            solutionSan = listOf("Nxe5", "Bxd1", "Bxf7+", "Ke7", "Nd5#"),
            explanation = "Légal's immortal queen sacrifice: play Nxe5! leaving the queen en prise. After Bxd1, Bxf7+ Ke7 Nd5# completes a textbook minor-piece mate."
        ),
        ChessPuzzle(
            id = "pz_2130_black_anastasia_mate",
            title = "Black's Anastasia Mate",
            elo = 2130,
            theme = PuzzleTheme.MATE,
            fen = "3q2k1/5ppp/7r/8/8/8/4n1PP/5R1K b - - 0 1",
            solutionSan = listOf("Rxh2+", "Kxh2", "Qh4#"),
            explanation = "Mirroring Anastasia's Mate for Black: sacrifice the rook on h2 to pull White's king to the h-file, then mate with Qh4#."
        ),
        ChessPuzzle(
            id = "pz_2155_double_rook_interference",
            title = "Pinning the Final Defender",
            elo = 2155,
            theme = PuzzleTheme.PIN_SKEWER,
            fen = "4rbk1/5p1p/5PpQ/8/8/8/5PPP/4R1K1 w - - 0 1",
            solutionSan = listOf("Rxe8", "Kh8", "Qxf8#"),
            explanation = "Qxf8+ fails to Kxf8, so play the icy Rxe8! first—pinning the f8 bishop to the king so Qxf8# is completely unstoppable."
        ),
        ChessPuzzle(
            id = "pz_2185_black_interference_mate",
            title = "Black's Pinning Blow",
            elo = 2185,
            theme = PuzzleTheme.PIN_SKEWER,
            fen = "4r1k1/5ppp/8/8/8/5pPq/5P1P/4RBK1 b - - 0 1",
            solutionSan = listOf("Rxe1", "Kh1", "Qxf1#"),
            explanation = "Bxh3 is illegal once Black plays Rxe1!—pinning White's bishop to the king and forcing Qxf1# on the very next move."
        ),

        // TIER 6: MASTER (2200–2400 Elo)
        ChessPuzzle(
            id = "pz_2210_queen_sac_corridor",
            title = "Pinned-Rook Back-Rank Mate",
            elo = 2210,
            theme = PuzzleTheme.SACRIFICE,
            fen = "6rk/5ppp/5B2/8/6Q1/8/5PPP/4R1K1 w - - 0 1",
            solutionSan = listOf("Qxg7+", "Rxg7", "Re8#"),
            explanation = "Sacrifice the queen with Qxg7+! to drag Black's rook into an absolute pin along the a1–h8 diagonal, leaving it helpless against Re8#."
        ),
        ChessPuzzle(
            id = "pz_2230_double_bishop_sac_mate",
            title = "Three-Move Anastasia",
            elo = 2230,
            theme = PuzzleTheme.SACRIFICE,
            fen = "5rk1/5ppp/8/3N4/8/7R/5PPP/3Q2K1 w - - 0 1",
            solutionSan = listOf("Ne7+", "Kh8", "Rxh7+", "Kxh7", "Qh5#"),
            explanation = "Drive the king into the corner with Ne7+ Kh8, then unleash the rook sacrifice Rxh7+ Kxh7 followed by Qh5#."
        ),
        ChessPuzzle(
            id = "pz_2250_smothered_double_check",
            title = "Black's Full Philidor Legacy",
            elo = 2250,
            theme = PuzzleTheme.SACRIFICE,
            fen = "6k1/5ppp/1q6/8/4n3/8/6PP/4R2K b - - 0 1",
            solutionSan = listOf("Nf2+", "Kg1", "Nh3+", "Kh1", "Qg1+", "Rxg1", "Nf2#"),
            explanation = "Execute the full 4-move smothered mate from Black's side: Nf2+ Kg1, double check Nh3+ Kh1, queen sacrifice Qg1+ Rxg1, and Nf2#!"
        ),
        ChessPuzzle(
            id = "pz_2270_hook_mate_forcing",
            title = "Master h-File Clearance",
            elo = 2270,
            theme = PuzzleTheme.SACRIFICE,
            fen = "1q3rk1/5p1p/4n3/5P1Q/8/3R4/1B3PPP/6K1 w - - 0 1",
            solutionSan = listOf("Qxh7+", "Kxh7", "Rh3+", "Kg8", "Rh8#"),
            explanation = "Every direct rook or queen check fails to ...Qxg3 or ...Ng7. Sacrifice the queen with Qxh7+! Kxh7, swing Rh3+ Kg8, and deliver Rh8#."
        ),
        ChessPuzzle(
            id = "pz_2295_arabian_rook_clearance",
            title = "Black's Double-Check Sac",
            elo = 2295,
            theme = PuzzleTheme.SACRIFICE,
            fen = "2kr3r/pppb1ppp/3q4/4N3/8/8/PPP2PPP/R1B1KB1R b - - 0 1",
            solutionSan = listOf("Qd1+", "Kxd1", "Bg4+", "Ke1", "Rd1#"),
            explanation = "Sacrifice the queen with Qd1+! After forced Kxd1, Bg4+ unleashes a lethal double check from bishop and rook, forcing Ke1 and Rd1#."
        ),
        ChessPuzzle(
            id = "pz_2315_epaulette_queen_sac",
            title = "Epaulette Queen Sacrifice",
            elo = 2315,
            theme = PuzzleTheme.SACRIFICE,
            fen = "3rkr2/3qp3/8/8/8/Q7/4RPPP/4R1K1 w - - 0 1",
            solutionSan = listOf("Qxe7+", "Qxe7", "Rxe7#"),
            explanation = "Black's own rooks hem the king in on both sides: sacrifice the queen on e7 to clear the defending queen, then deliver Epaulette Mate with Rxe7#."
        ),
        ChessPuzzle(
            id = "pz_2335_queen_fork_clearance",
            title = "The Saavedra Underpromotion",
            elo = 2335,
            theme = PuzzleTheme.ENDGAME,
            fen = "8/2P5/8/8/3r4/8/2K5/k7 w - - 0 1",
            solutionSan = listOf("c8=R", "Ra4", "Kb3"),
            explanation = "The immortal Saavedra study! Promoting to a queen fails to 1...Rc4+! 2.Qxc4 stalemate. Only c8=R!! threatens Ra8#, forcing Ra4, and Kb3! forks rook and mate."
        ),
        ChessPuzzle(
            id = "pz_2355_discovered_queen_sac",
            title = "Black's h-File Queen Sac",
            elo = 2355,
            theme = PuzzleTheme.SACRIFICE,
            fen = "6k1/1b3ppp/3r4/8/5p1q/4N3/5P1P/1Q3RK1 b - - 0 1",
            solutionSan = listOf("Qxh2+", "Kxh2", "Rh6+", "Kg1", "Rh1#"),
            explanation = "Direct checks allow White to block or capture. Sacrifice the queen with Qxh2+! Kxh2, swing Rh6+ Kg1, and finish with Rh1#."
        ),
        ChessPuzzle(
            id = "pz_2375_dovetail_deflection",
            title = "Overloading Both Defenders",
            elo = 2375,
            theme = PuzzleTheme.SACRIFICE,
            fen = "2r3k1/3q1ppp/8/8/8/2Q5/4RPPP/4R1K1 w - - 0 1",
            solutionSan = listOf("Qxc8+", "Qxc8", "Re8+", "Qxe8", "Rxe8#"),
            explanation = "Re8+ fails because Black's queen and rook both guard e8. Sacrifice with Qxc8+! Qxc8 to deflect the queen, then overwhelm e8 with Re8+ Qxe8 Rxe8#."
        ),
        ChessPuzzle(
            id = "pz_2390_master_queen_sac_mate",
            title = "Rook Deflection to Mate",
            elo = 2390,
            theme = PuzzleTheme.SACRIFICE,
            fen = "4r1k1/6pp/8/3N4/8/5Q2/6PP/5RK1 w - - 0 1",
            solutionSan = listOf("Qf8+", "Rxf8", "Ne7+", "Kh8", "Rxf8#"),
            explanation = "Ne7+ fails to Rxe7. Deflect the rook off the e-file with the stunning queen sacrifice Qf8+! Rxf8—now e7 is unguarded, forcing Ne7+ Kh8 and Rxf8#."
        ),
        ChessPuzzle(
            id = "pz_2400_grandmaster_finale",
            title = "Double-Pin Grandmaster Finale",
            elo = 2400,
            theme = PuzzleTheme.SACRIFICE,
            fen = "2r2rk1/5p1p/8/6q1/2Q5/1B6/1B2RPPP/4R1K1 w - - 0 1",
            solutionSan = listOf("Qxf7+", "Rxf7", "Re8+", "Rxe8", "Rxe8#"),
            explanation = "Grandmaster geometry: sacrifice the queen on f7! With b2 sealing g7/h8, Rxf7 is forced—pinning the rook via Bb3 so Re8+ Rxe8 Rxe8# is unstoppable."
        )
    )
}
