package com.offlinechess.review.training

internal object MiddlegameTacticsDataPart2 {

    val motifs: List<TacticMotifGroup> = listOf(
        // 9. ZWISCHENZUG (IN-BETWEEN MOVE)
        TacticMotifGroup(
            id = "motif_zwischenzug",
            name = "Zwischenzug (In-Between Move)",
            category = TacticCategory.GEOMETRY_TEMPO,
            tagline = "Skip the automatic recapture to slip in a forcing check or bigger threat first.",
            guideOverview = "Instead of recapturing reflexively during a trade, insert an unexpected intermediate move—usually a check, mate threat, or queen attack—that completely changes the material balance before you recapture.",
            recognitionSignals = listOf(
                "Your opponent just captured a piece expecting an automatic recapture.",
                "Before recapturing, check if you have a forcing check, checkmate threat, or attack on their queen.",
                "An in-between check can rescue a piece or win an extra tempo before taking back."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_zwis_1",
                    motifId = "motif_zwischenzug",
                    title = "In-Between Back-Rank Check",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "3r2k1/5ppp/8/2q5/8/8/2Q2PPP/3R2K1 w - - 0 1",
                    solutionSan = listOf("Rxd8+", "Qf8", "Rxf8+", "Kxf8", "Qxc5+"),
                    signalHint = "Don't trade queens on c5—slip in a back-rank check first to win Black's rook with tempo!",
                    takeaway = "Rxd8+! forces Qf8, letting White capture the rook and queen with check to emerge a full rook ahead."
                ),
                MiddlegameTacticDrill(
                    id = "mt_zwis_2",
                    motifId = "motif_zwischenzug",
                    title = "Check Before Capturing the Queen",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "3qk2r/pp3ppp/8/2b5/2BQ4/8/PP3PPP/3R2K1 w k - 0 1",
                    solutionSan = listOf("Bxf7+", "Kxf7", "Qxd8"),
                    signalHint = "Black's c5 bishop attacks your queen—don't trade Qxd8+ automatically! Slip in a check on f7 first!",
                    takeaway = "Bxf7+! is a classic Zwischenzug: it drags Black's king away from defending d8 before White captures Qxd8 cleanly."
                ),
                MiddlegameTacticDrill(
                    id = "mt_zwis_3",
                    motifId = "motif_zwischenzug",
                    title = "Black's f2 Check Zwischenzug",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "3r2k1/pp3ppp/8/2bq4/8/8/PP2PPPP/3QK2R b K - 0 1",
                    solutionSan = listOf("Bxf2+", "Kxf2", "Qxd1"),
                    signalHint = "Don't trade queens on d1 immediately—slip in a forcing check on f2 to pull White's king away from d1!",
                    takeaway = "Bxf2+! is a decisive Zwischenzug: Kf1 allows Qxd1#, and Kxf2 abandons the d1 queen to Qxd1."
                ),
                MiddlegameTacticDrill(
                    id = "mt_zwis_4",
                    motifId = "motif_zwischenzug",
                    title = "Ignore the Queen Trade",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "4r1k1/1p3ppp/8/p7/1q6/2Q5/PP3PPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Rxe8+", "Qf8", "Rxf8+"),
                    signalHint = "Black's queen on b4 offers a trade on c3—ignore it and look for a forcing in-between check on the back rank!",
                    takeaway = "Instead of trading queens on b4, the Zwischenzug Rxe8+! forces Qf8, letting Rxf8+ leave White a full queen ahead."
                )
            )
        ),

        // 10. CLEARANCE & LINE OPENING
        TacticMotifGroup(
            id = "motif_clearance",
            name = "Clearance & Line Opening",
            category = TacticCategory.GEOMETRY_TEMPO,
            tagline = "Sacrifice a piece with tempo to vacate a vital square, file, or diagonal for a deadly follow-up.",
            guideOverview = "Sometimes your own piece is standing on the exact square or file another piece needs to deliver mate or a fork. A clearance sacrifice clears the road with check or a forcing threat so the follow-up lands unstoppable.",
            recognitionSignals = listOf(
                "One of your own pieces blocks a rook, bishop, or queen from a mating square or key diagonal.",
                "Moving the blocking piece away with check or sacrifice vacates a crucial landing square.",
                "Opening a pawn file (like the h-file or g-file) with a sacrifice lets heavy pieces invade immediately."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_clear_1",
                    motifId = "motif_clearance",
                    title = "Clear the h-File for the Queen",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "5r1k/5ppp/7R/8/8/7Q/1B3PPP/6K1 w - - 0 1",
                    solutionSan = listOf("Rxh7+", "Kg8", "Rxg7#"),
                    signalHint = "Your rook on h6 blocks the queen on h3—clear the h-file with a forcing capture on h7!",
                    takeaway = "Rxh7+! clears the h-file so the queen guards h7, forcing Kg8 and allowing the lethal mate Rxg7#."
                ),
                MiddlegameTacticDrill(
                    id = "mt_clear_2",
                    motifId = "motif_clearance",
                    title = "Boden's Diagonal Clearance",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "2kr4/pp1n1ppp/2p5/8/5B2/2Q5/PPP2PPP/2KR1B1R w - - 0 1",
                    solutionSan = listOf("Qxc6+", "bxc6", "Ba6#"),
                    signalHint = "Black's c6 pawn is the only obstacle blocking your light-squared bishop from delivering mate on a6!",
                    takeaway = "Qxc6+!! is a dramatic diagonal-clearance sacrifice: bxc6 rips open a6–c8 so Ba6# delivers crisp checkmate."
                ),
                MiddlegameTacticDrill(
                    id = "mt_clear_3",
                    motifId = "motif_clearance",
                    title = "Rook Clearance Opens the Mate Square",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "5r1k/4N1pp/8/8/8/7R/5PPP/3Q2K1 w - - 0 1",
                    solutionSan = listOf("Rxh7+", "Kxh7", "Qh5#"),
                    signalHint = "Black's h7 pawn blocks the h-file—sacrifice your rook to clear h7 and drag the king onto the open file!",
                    takeaway = "Rxh7+! clears the h-file and decoys Black's king to h7, allowing Qh5# (supported by Ne7) to finish cleanly."
                ),
                MiddlegameTacticDrill(
                    id = "mt_clear_4",
                    motifId = "motif_clearance",
                    title = "Black's h-File Clearance Sac",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "6k1/1b3ppp/3r4/8/5p1q/4N3/5P1P/1Q3RK1 b - - 0 1",
                    solutionSan = listOf("Qxh2+", "Kxh2", "Rh6+", "Kg1", "Rh1#"),
                    signalHint = "White's h2 pawn shields the corner—sacrifice your queen on h2 to clear the h-file for your rook!",
                    takeaway = "Qxh2+!! clears the h-file with check, letting Black swing Rh6+ and finish with Rh1# supported by the b7 bishop."
                )
            )
        ),

        // 11. TRAPPED PIECE
        TacticMotifGroup(
            id = "motif_trapped_piece",
            name = "Trapped Piece",
            category = TacticCategory.GEOMETRY_TEMPO,
            tagline = "Cut off every retreat square of an overextended enemy bishop, knight, rook, or queen.",
            guideOverview = "Pieces that venture deep into enemy territory—like a greedy bishop grabbing b2/h2 or a knight landing on the rim—often run out of safe escape squares. Seal the exit first, then attack the trapped piece.",
            recognitionSignals = listOf(
                "An enemy bishop, rook, or queen is deep behind your pawn structure with few legal moves.",
                "One pawn push seals the final retreat square before you attack the piece.",
                "Knights on the edge (a5/h5) or bishops tucked behind pawn chains are prime targets."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_trap_1",
                    motifId = "motif_trapped_piece",
                    title = "Noah's Ark Bishop Snare",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "r1bqkbnr/5ppp/p2p4/1pp5/4P3/1B6/PPPQ1PPP/RNB1K2R b KQkq - 0 9",
                    solutionSan = listOf("c4", "Bxc4", "bxc4"),
                    signalHint = "White's light-squared bishop on b3 has zero safe squares on the a2–g8 diagonal once you advance your c-pawn!",
                    takeaway = "c4! slams the door on White's bishop (Noah's Ark Trap), winning a full minor piece cleanly."
                ),
                MiddlegameTacticDrill(
                    id = "mt_trap_2",
                    motifId = "motif_trapped_piece",
                    title = "Trapping the Bishop on g6",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "r2q1rk1/ppp2ppp/2n3b1/8/6PP/3P1N2/PPP2P2/R1BQ1RK1 w - - 0 1",
                    solutionSan = listOf("h5", "Bxh5", "gxh5"),
                    signalHint = "Black's bishop on g6 forgot to make an escape square with ...h6—every retreat is covered by your pawns!",
                    takeaway = "h5! traps the g6 bishop completely; Black has no retreat and must surrender the bishop for a single pawn."
                ),
                MiddlegameTacticDrill(
                    id = "mt_trap_3",
                    motifId = "motif_trapped_piece",
                    title = "Snaring the Queen in Mid-Board",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "r1b2rk1/p4ppp/1p6/2p5/1qP5/2NP4/PPQB1PPP/R4RK1 w - - 0 1",
                    solutionSan = listOf("a3", "Qxc4", "dxc4"),
                    signalHint = "Every retreat square around Black's queen on b4 is already controlled by your minor pieces and queen—attack it with a pawn!",
                    takeaway = "a3! catches Black's queen in a complete net: a5, a4, b5, b3, and c4 are all covered, forcing Qxc4 dxc4."
                ),
                MiddlegameTacticDrill(
                    id = "mt_trap_4",
                    motifId = "motif_trapped_piece",
                    title = "Trapping the Rim Knight",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "r2q1rk1/pp3ppp/2p5/n7/3P4/2P2N2/PPQ2PPP/R3RBK1 w - - 0 1",
                    solutionSan = listOf("b4", "Nc4", "Bxc4"),
                    signalHint = "Black's knight on a5 is stranded on the rim—b7 and c6 are blocked by its own pawns and c4 is watched by your f1 bishop!",
                    takeaway = "A knight on the rim is dim: b4! leaves the a5 knight with no safe square, winning a full piece."
                )
            )
        ),

        // 12. X-RAY & WINDMILL
        TacticMotifGroup(
            id = "motif_xray_windmill",
            name = "X-Ray & Windmill",
            category = TacticCategory.GEOMETRY_TEMPO,
            tagline = "Attack or defend right through enemy pieces—or loop discovered checks to harvest the entire board.",
            guideOverview = "An X-ray sees through an intervening enemy piece to defend your own attacker or strike a back-rank target. A windmill alternates direct checks and discovered checks to win huge material with zero counterplay.",
            recognitionSignals = listOf(
                "Your rook or queen indirectly defends a capture square through an enemy defender.",
                "A bishop and rook (or queen) line up against an enemy king pinned in the corner, enabling repeating discovered checks.",
                "A seemingly defended back-rank square collapses because your slider X-rays straight through it."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_xray_1",
                    motifId = "motif_xray_windmill",
                    title = "Back-Rank X-Ray Through the Queen",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "R2qr1k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Rxe8+", "Qxe8", "Rxe8#"),
                    signalHint = "Your rook on a8 is X-raying the e8 square right through Black's queen on d8!",
                    takeaway = "Rxe8+! forces Qxe8, removing Black's queen from the 8th rank so your a8 rook finishes the X-ray with Rxe8#."
                ),
                MiddlegameTacticDrill(
                    id = "mt_xray_2",
                    motifId = "motif_xray_windmill",
                    title = "Classic Rook-Bishop Windmill",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "5r1k/q2p2Rp/8/8/8/8/1B3PPP/6K1 w - - 0 1",
                    solutionSan = listOf("Rxd7+", "Kg8", "Rg7+", "Kh8", "Rxa7+"),
                    signalHint = "Your rook on g7 masks the b2 bishop aimed at h8—clear d7 with a discovered check, swing back to g7+, then scoop up the queen!",
                    takeaway = "The Windmill in action: Rxd7+ Kg8 Rg7+ Kh8 Rxa7+ harvests Black's pawn and queen with unstoppable alternating checks."
                ),
                MiddlegameTacticDrill(
                    id = "mt_xray_3",
                    motifId = "motif_xray_windmill",
                    title = "Black's First-Rank X-Ray Mate",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "4r1k1/5ppp/8/8/8/8/5PPP/r2QR1K1 b - - 0 1",
                    solutionSan = listOf("Rxe1+", "Qxe1", "Rxe1#"),
                    signalHint = "Your rook on a1 X-rays the e1 square right through White's queen on d1!",
                    takeaway = "Rxe1+! pulls White's queen off d1 so your a1 rook completes the X-ray with Rxe1#."
                ),
                MiddlegameTacticDrill(
                    id = "mt_xray_4",
                    motifId = "motif_xray_windmill",
                    title = "Windmill Harvest of the Queen",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "r6k/pq3pRp/8/1p6/8/8/1B4PP/6K1 w - - 0 1",
                    solutionSan = listOf("Rxf7+", "Kg8", "Rg7+", "Kh8", "Rxb7+"),
                    signalHint = "Black's f7 pawn shields the b7 queen—use the b2/g7 windmill battery to strip f7 away first!",
                    takeaway = "Rxf7+! Kg8 Rg7+ Kh8 Rxb7+ uses the classic windmill to clear f7 with tempo and win Black's queen with discovered check."
                )
            )
        ),

        // 13. GREEK GIFT & KINGSIDE SACRIFICE
        TacticMotifGroup(
            id = "motif_greek_gift",
            name = "Greek Gift & Kingside Sacrifice",
            category = TacticCategory.KING_ATTACKS,
            tagline = "Shatter the castled king's fortress with Bxh7+ and a wave of queen, knight, and rook checks.",
            guideOverview = "The classic Greek Gift sacrifices a light-squared bishop on h7 (or h2) when the opponent lacks a knight on f6 (f3). Follow immediately with Ng5+ and Qh5 to force checkmate or decisive material gain.",
            recognitionSignals = listOf(
                "Opponent castled kingside with NO knight on f6 (f3) defending h7 (h2).",
                "Your light-squared bishop aims at h7, your knight can jump to g5+, and your queen can reach h5.",
                "Pawn sacrifices or exchange sacrifices on g7/f7 crack open the castled king's cover."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_greek_1",
                    motifId = "motif_greek_gift",
                    title = "The Classic Greek Gift Attack",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "r1b2rk1/ppqn1ppp/4p3/3pP3/3P4/2PB1N2/PP3PPP/R1BQ1RK1 w - - 0 1",
                    solutionSan = listOf("Bxh7+", "Kxh7", "Ng5+", "Kg8", "Qh5"),
                    signalHint = "Black's king has no f6 knight guarding h7, your d3 bishop aims at h7, and Ng5+ followed by Qh5 is ready!",
                    takeaway = "The textbook Greek Gift: Bxh7+! Kxh7 Ng5+ Kg8 Qh5 creates an unstoppable mating attack on h7."
                ),
                MiddlegameTacticDrill(
                    id = "mt_greek_2",
                    motifId = "motif_greek_gift",
                    title = "Double Bishop Sacrifice (Lasker)",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "r4rk1/ppq2ppp/4p3/3p4/8/1P1B4/PB3PPP/R2Q1RK1 w - - 0 1",
                    solutionSan = listOf("Bxh7+", "Kxh7", "Qh5+", "Kg8", "Bxg7"),
                    signalHint = "Both your bishops aim straight at Black's castled king—sacrifice on h7 first, bring the queen with check, then smash g7!",
                    takeaway = "Lasker's immortal Double Bishop Sacrifice (Bxh7+! Kxh7 Qh5+ Kg8 Bxg7!) completely destroys Black's castled king shelter."
                ),
                MiddlegameTacticDrill(
                    id = "mt_greek_3",
                    motifId = "motif_greek_gift",
                    title = "Black's Greek Gift on h2",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "r2q1rk1/pp3ppp/3bpn2/3p4/3Pp3/2P1P3/PPQN1PPP/R1B2RK1 b - - 0 1",
                    solutionSan = listOf("Bxh2+", "Kxh2", "Ng4+", "Kg1", "Qh4"),
                    signalHint = "White's f3 knight is missing—sacrifice the d6 bishop on h2, jump Ng4+, and swing your queen to h4!",
                    takeaway = "Bxh2+! Kxh2 Ng4+ Kg1 Qh4 delivers a textbook Greek Gift attack for Black with an unstoppable threat on h2."
                ),
                MiddlegameTacticDrill(
                    id = "mt_greek_4",
                    motifId = "motif_greek_gift",
                    title = "g6 Fortress Demolition",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "r4rk1/pp3p1p/2n3p1/7Q/8/1BB3R1/PP3PPP/6K1 w - - 0 1",
                    solutionSan = listOf("Rxg6+", "hxg6", "Qh8#"),
                    signalHint = "Black's f7 pawn is pinned to the king by your b3 bishop, and c3 eyes h8—demolish g6 with a rook sacrifice!",
                    takeaway = "Rxg6+!! exploits the f7 pin so hxg6 is completely forced, opening the h-file for the crushing finish Qh8#."
                )
            )
        ),

        // 14. BACK-RANK & CORRIDOR TACTICS
        TacticMotifGroup(
            id = "motif_back_rank",
            name = "Back-Rank & Corridor Tactics",
            category = TacticCategory.KING_ATTACKS,
            tagline = "Exploit a castled king trapped behind its own wall of pawns with rook invasions and queen decoys.",
            guideOverview = "When a king sits on the 1st or 8th rank behind three unmoved pawns (no 'luft'), any undefended invasion along that rank delivers instant checkmate—powering devastating deflections and double-rook combinations.",
            recognitionSignals = listOf(
                "Opponent's castled king is sealed behind three unmoved pawns (f7–g7–h7 or f2–g2–h2).",
                "One or two enemy heavy pieces are tied down strictly to defending the back rank.",
                "A queen or rook sacrifice can overwhelm or deflect the back-rank guards."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_back_1",
                    motifId = "motif_back_rank",
                    title = "Overpowering the Back Rank",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "3r2k1/pp3ppp/8/8/8/8/PP2RPPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Re8+", "Rxe8", "Rxe8#"),
                    signalHint = "Black's king has no escape square and only one rook guards e8—use your doubled rooks!",
                    takeaway = "Doubled rooks overpower a single back-rank defender: trade on e8 with check and deliver Rxe8#."
                ),
                MiddlegameTacticDrill(
                    id = "mt_back_2",
                    motifId = "motif_back_rank",
                    title = "Queen Sacrifice Opens the 8th Rank",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "2rr2k1/pp3ppp/8/3Q4/8/8/PP3PPP/3R2K1 w - - 0 1",
                    solutionSan = listOf("Qxd8+", "Rxd8", "Rxd8#"),
                    signalHint = "Black has two rooks guarding the 8th rank, but you have a queen and rook battery lined up on d8!",
                    takeaway = "Qxd8+! sacrifices the queen to remove both back-rank defenders, allowing Rxd8# to finish cleanly."
                ),
                MiddlegameTacticDrill(
                    id = "mt_back_3",
                    motifId = "motif_back_rank",
                    title = "Black's Corridor Rook Invasion",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "4r1k1/pp3ppp/8/8/8/8/PP2rPPP/3RR1K1 b - - 0 1",
                    solutionSan = listOf("Rxe1+", "Rxe1", "Rxe1#"),
                    signalHint = "White's king is trapped behind f2–g2–h2 and your rooks outnumber White's defenders on e1!",
                    takeaway = "Rxe1+ Rxe1 Rxe1# punishes White's lack of luft along the 1st rank."
                ),
                MiddlegameTacticDrill(
                    id = "mt_back_4",
                    motifId = "motif_back_rank",
                    title = "Adams-Style Queen Deflection",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "4r1k1/pp1q1ppp/8/8/1Q6/8/PP2RPPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Qb5", "Qxb5", "Rxe8+", "Qxe8", "Rxe8#"),
                    signalHint = "Black's queen on d7 is the sole extra guard of e8—offer your own queen right in its path to deflect it!",
                    takeaway = "Qb5!! is an immortal back-rank deflection: Qxb5 allows Rxe8+ Qxe8 Rxe8#, and Black has no safe square to keep e8 guarded."
                )
            )
        ),

        // 15. SMOTHERED & PATTERNED MATES
        TacticMotifGroup(
            id = "motif_patterned_mates",
            name = "Smothered & Patterned Mates",
            category = TacticCategory.KING_ATTACKS,
            tagline = "Master chess's timeless mating patterns—Philidor's Smothered Mate, Arabian Mate, Opera Mate, and Epaulette Mate.",
            guideOverview = "Recognizing classic mating geometry lets you spot 3-to-5 move checkmates in seconds. Memorize the exact piece cooperation behind Smothered, Arabian, Opera, and Epaulette mates.",
            recognitionSignals = listOf(
                "Enemy king is boxed into the corner while your knight can hop to f7/f2 or g6/g3.",
                "A rook and knight cooperate on the 7th/8th rank against a cornered king (Arabian Mate).",
                "A bishop controls the escape diagonal while a rook delivers mate along the back rank (Opera Mate)."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_mate_1",
                    motifId = "motif_patterned_mates",
                    title = "Philidor's Legacy (Smothered Mate)",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "5r1k/6pp/7N/8/8/1Q6/5PPP/6K1 w - - 0 1",
                    solutionSan = listOf("Qg8+", "Rxg8", "Nf7#"),
                    signalHint = "Sacrifice your queen right next to Black's cornered king so Black's own rook traps the king inside!",
                    takeaway = "Philidor's Legacy: Qg8+! forces Rxg8, sealing the king inside a box so Nf7# delivers a pure Smothered Mate."
                ),
                MiddlegameTacticDrill(
                    id = "mt_mate_2",
                    motifId = "motif_patterned_mates",
                    title = "Arabian Mate",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "7k/5R2/5N2/8/8/8/8/6K1 w - - 0 1",
                    solutionSan = listOf("Rh7#"),
                    signalHint = "Your knight on f6 already seals g8 and h7—slide the rook to h7 for the ancient Arabian Mate!",
                    takeaway = "In the Arabian Mate, knight and rook work in total harmony: the knight covers g8 and protects the mating rook on h7."
                ),
                MiddlegameTacticDrill(
                    id = "mt_mate_3",
                    motifId = "motif_patterned_mates",
                    title = "Morphy's Opera Mate",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w k - 0 16",
                    solutionSan = listOf("Qb8+", "Nxb8", "Rd8#"),
                    signalHint = "Paul Morphy's immortal finish: sacrifice your queen on b8 to deflect the d7 knight off d8!",
                    takeaway = "Qb8+!! Nxb8 Rd8# is the legendary Opera Mate—the g5 bishop seals e7 and guards the mating rook on d8."
                ),
                MiddlegameTacticDrill(
                    id = "mt_mate_4",
                    motifId = "motif_patterned_mates",
                    title = "Epaulette Mate Finish",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "3rkr2/3qp3/8/8/8/Q7/4RPPP/4R1K1 w - - 0 1",
                    solutionSan = listOf("Qxe7+", "Qxe7", "Rxe7#"),
                    signalHint = "Black's own rooks sit like shoulder pads on d8 and f8—clear the defending queen on e7 to mate right down the center!",
                    takeaway = "Qxe7+! Qxe7 Rxe7# completes the Epaulette Mate, turning Black's own flanking rooks into prison walls."
                )
            )
        ),

        // 16. DESPERADO & COUNTER-TACTICS
        TacticMotifGroup(
            id = "motif_desperado",
            name = "Desperado & Counter-Tactics",
            category = TacticCategory.KING_ATTACKS,
            tagline = "When a piece is doomed anyway, sell its life for maximum material—or turn defense into a lethal counter-blow.",
            guideOverview = "A desperado piece is already trapped or en prise during a mutual attack. Instead of passively accepting its loss, use it to capture an enemy piece (or check) first so you emerge ahead after the dust settles.",
            recognitionSignals = listOf(
                "Both sides have hanging pieces at the same time—capture with your doomed piece first!",
                "A trapped minor piece can take a pawn or piece before dying, turning a loss into an equal or winning trade.",
                "Before defending a threat passively, check if a counter-attack or desperado capture wins material outright."
            ),
            drills = listOf(
                MiddlegameTacticDrill(
                    id = "mt_desp_1",
                    motifId = "motif_desperado",
                    title = "Desperado Bishop Strikes First",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "r2q1rk1/ppp2pp1/2n2n1p/5bB1/6P1/2N5/PPP2P1P/R2Q1RK1 w - - 0 1",
                    solutionSan = listOf("Bxf6", "Qxf6", "gxf5"),
                    signalHint = "Both g5 and f5 bishops are attacked by pawns—don't play gxf5 yet! Sell your doomed g5 bishop with tempo first!",
                    takeaway = "Bxf6! is a textbook desperado: attacking Black's queen forces Qxf6, after which gxf5 wins a clean full piece."
                ),
                MiddlegameTacticDrill(
                    id = "mt_desp_2",
                    motifId = "motif_desperado",
                    title = "Black's Desperado Bishop Trade",
                    difficulty = TacticDifficulty.CLUB,
                    fen = "r2q1rk1/ppp2ppp/2np4/8/1b2p3/P1N2N2/1PPQ1PPP/R4RK1 b - - 0 1",
                    solutionSan = listOf("Bxc3", "Qxc3", "exf3"),
                    signalHint = "Both your b4 bishop and White's f3 knight are attacked by pawns—trade your doomed bishop for a knight with tempo first!",
                    takeaway = "Bxc3! sells the attacked b4 bishop for a knight while hitting White's queen, letting exf3 win a full piece."
                ),
                MiddlegameTacticDrill(
                    id = "mt_desp_3",
                    motifId = "motif_desperado",
                    title = "Desperado Rook Wins a Knight",
                    difficulty = TacticDifficulty.ADVANCED,
                    fen = "r5k1/nR3ppp/2b5/4r3/5B2/7P/5PP1/6K1 w - - 0 1",
                    solutionSan = listOf("Rxa7", "Rxa7", "Bxe5"),
                    signalHint = "Both your b7 rook and Black's e5 rook are attacked by bishops—sell your doomed b7 rook for maximum value first!",
                    takeaway = "Rxa7! is a sharp desperado: Black must recapture Rxa7 (to avoid losing the a8 rook), after which Bxe5 leaves White a full knight ahead."
                ),
                MiddlegameTacticDrill(
                    id = "mt_desp_4",
                    motifId = "motif_desperado",
                    title = "Desperado Queen Snatches a Rook",
                    difficulty = TacticDifficulty.MASTER,
                    fen = "2r2rk1/pp3ppp/4bq2/6B1/2Q5/8/PP3PPP/3R2K1 w - - 0 1",
                    solutionSan = listOf("Qxc8", "Rxc8", "Bxf6"),
                    signalHint = "Both queens are attacked by bishops—don't play Bxf6 yet! Use your doomed queen on c4 to snatch a rook first!",
                    takeaway = "Qxc8!! is a master-class desperado: Black must recapture Rxc8 (or lose even more), after which Bxf6 leaves White a full rook ahead."
                )
            )
        )
    )
}
