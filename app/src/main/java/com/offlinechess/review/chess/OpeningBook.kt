package com.offlinechess.review.chess

data class OpeningInfo(
    val eco: String,
    val name: String
)

/**
 * Offline ECO opening book indexed by exact SAN move sequences (canonicalized without +/#).
 * Covers major A00-E99 lines so early opening moves are labeled as Book and display ECO names.
 */
object OpeningBook {

    private data class BookEntry(
        val moves: List<String>,
        val eco: String,
        val name: String
    )

    private val entries: List<BookEntry> = listOf(
        // A00-A39 Flank Openings
        book("A00", "Polish (Sokolsky) Opening", "b4"),
        book("A01", "Nimzo-Larsen Attack", "b3"),
        book("A04", "Reti Opening", "Nf3"),
        book("A06", "Reti Opening: Nimzo-Larsen Variation", "Nf3", "d5", "b3"),
        book("A09", "Reti Opening: Advance Variation", "Nf3", "d5", "c4"),
        book("A10", "English Opening", "c4"),
        book("A13", "English Opening: Agincourt Defense", "c4", "e6"),
        book("A15", "English Opening: Anglo-Indian Defense", "c4", "Nf6"),
        book("A20", "English Opening: Reversed Sicilian", "c4", "e5"),
        book("A22", "English Opening: Bremen System", "c4", "e5", "Nc3", "Nf6"),
        book("A25", "English Opening: Closed System", "c4", "e5", "Nc3", "Nc6"),
        book("A40", "Queen's Pawn Game", "d4"),
        book("A45", "Trompowsky Attack", "d4", "Nf6", "Bg5"),
        book("A50", "Indian Defense", "d4", "Nf6", "c4"),
        book("A52", "Budapest Gambit", "d4", "Nf6", "c4", "e5"),
        book("A56", "Benoni Defense", "d4", "Nf6", "c4", "c5"),
        book("A57", "Benko Gambit", "d4", "Nf6", "c4", "c5", "d5", "b5"),
        book("A60", "Modern Benoni", "d4", "Nf6", "c4", "c5", "d5", "e6"),
        book("A80", "Dutch Defense", "d4", "f5"),
        book("A87", "Dutch Defense: Leningrad Variation", "d4", "f5", "g3", "Nf6", "Bg2", "g6", "Nf3", "Bg7"),

        // B00-B19 Semi-Open Games
        book("B00", "King's Pawn Opening", "e4"),
        book("B01", "Scandinavian Defense", "e4", "d5"),
        book("B01", "Scandinavian Defense: Main Line", "e4", "d5", "exd5", "Qxd5", "Nc3", "Qa5"),
        book("B01", "Scandinavian Defense: Modern Variation", "e4", "d5", "exd5", "Nf6"),
        book("B02", "Alekhine Defense", "e4", "Nf6"),
        book("B06", "Modern Defense", "e4", "g6"),
        book("B07", "Pirc Defense", "e4", "d6", "d4", "Nf6", "Nc3"),
        book("B10", "Caro-Kann Defense", "e4", "c6"),
        book("B12", "Caro-Kann Defense: Advance Variation", "e4", "c6", "d4", "d5", "e5"),
        book("B13", "Caro-Kann Defense: Exchange Variation", "e4", "c6", "d4", "d5", "exd5", "cxd5"),
        book("B14", "Caro-Kann Defense: Panov Attack", "e4", "c6", "d4", "d5", "exd5", "cxd5", "c4"),
        book("B18", "Caro-Kann Defense: Classical Variation", "e4", "c6", "d4", "d5", "Nc3", "dxe4", "Nxe4", "Bf5"),
        book("B19", "Caro-Kann Defense: Classical Main Line", "e4", "c6", "d4", "d5", "Nc3", "dxe4", "Nxe4", "Bf5", "Ng3", "Bg6", "h4", "h6"),

        // B20-B99 Sicilian Defense
        book("B20", "Sicilian Defense", "e4", "c5"),
        book("B21", "Sicilian Defense: Smith-Morra Gambit", "e4", "c5", "d4", "cxd4", "c3"),
        book("B22", "Sicilian Defense: Alapin Variation", "e4", "c5", "c3"),
        book("B23", "Sicilian Defense: Closed Sicilian", "e4", "c5", "Nc3"),
        book("B30", "Sicilian Defense: Old Sicilian", "e4", "c5", "Nf3", "Nc6"),
        book("B31", "Sicilian Defense: Rossolimo Attack", "e4", "c5", "Nf3", "Nc6", "Bb5"),
        book("B33", "Sicilian Defense: Sveshnikov Variation", "e4", "c5", "Nf3", "Nc6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "e5"),
        book("B35", "Sicilian Defense: Accelerated Dragon", "e4", "c5", "Nf3", "Nc6", "d4", "cxd4", "Nxd4", "g6"),
        book("B40", "Sicilian Defense: French Variation", "e4", "c5", "Nf3", "e6"),
        book("B44", "Sicilian Defense: Taimanov Variation", "e4", "c5", "Nf3", "e6", "d4", "cxd4", "Nxd4", "Nc6"),
        book("B50", "Sicilian Defense", "e4", "c5", "Nf3", "d6"),
        book("B52", "Sicilian Defense: Moscow Variation", "e4", "c5", "Nf3", "d6", "Bb5"),
        book("B56", "Sicilian Defense: Classical", "e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3"),
        book("B70", "Sicilian Defense: Dragon Variation", "e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "g6"),
        book("B76", "Sicilian Defense: Dragon Yugoslav Attack", "e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "g6", "Be3", "Bg7", "f3", "O-O", "Qd2"),
        book("B80", "Sicilian Defense: Scheveningen", "e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "e6"),
        book("B90", "Sicilian Defense: Najdorf Variation", "e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "a6"),
        book("B96", "Sicilian Defense: Najdorf, English Attack", "e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "a6", "Be3", "e5"),
        book("B97", "Sicilian Defense: Najdorf, Bg5", "e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "a6", "Bg5", "e6", "f4"),

        // C00-C19 French Defense
        book("C00", "French Defense", "e4", "e6"),
        book("C02", "French Defense: Advance Variation", "e4", "e6", "d4", "d5", "e5"),
        book("C01", "French Defense: Exchange Variation", "e4", "e6", "d4", "d5", "exd5", "exd5"),
        book("C03", "French Defense: Tarrasch Variation", "e4", "e6", "d4", "d5", "Nd2"),
        book("C11", "French Defense: Classical Variation", "e4", "e6", "d4", "d5", "Nc3", "Nf6"),
        book("C15", "French Defense: Winawer Variation", "e4", "e6", "d4", "d5", "Nc3", "Bb4"),

        // C20-C99 Open Games
        book("C20", "King's Pawn Game", "e4", "e5"),
        book("C23", "Bishop's Opening", "e4", "e5", "Bc4"),
        book("C25", "Vienna Game", "e4", "e5", "Nc3"),
        book("C30", "King's Gambit", "e4", "e5", "f4"),
        book("C40", "King's Knight Opening", "e4", "e5", "Nf3"),
        book("C41", "Philidor Defense", "e4", "e5", "Nf3", "d6"),
        book("C42", "Petrov's Defense", "e4", "e5", "Nf3", "Nf6"),
        book("C44", "Scotch Game", "e4", "e5", "Nf3", "Nc6", "d4", "exd4", "Nxd4"),
        book("C45", "Scotch Game: Classical Variation", "e4", "e5", "Nf3", "Nc6", "d4", "exd4", "Nxd4", "Bc5"),
        book("C46", "Three Knights Opening", "e4", "e5", "Nf3", "Nc6", "Nc3"),
        book("C47", "Four Knights Game", "e4", "e5", "Nf3", "Nc6", "Nc3", "Nf6"),
        book("C50", "Italian Game", "e4", "e5", "Nf3", "Nc6", "Bc4"),
        book("C50", "Italian Game: Giuoco Pianissimo", "e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "d3"),
        book("C51", "Italian Game: Evans Gambit", "e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "b4"),
        book("C53", "Italian Game: Giuoco Piano", "e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "c3"),
        book("C55", "Italian Game: Two Knights Defense", "e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6"),
        book("C57", "Italian Game: Fried Liver / Traxler", "e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6", "Ng5"),
        book("C60", "Ruy Lopez", "e4", "e5", "Nf3", "Nc6", "Bb5"),
        book("C65", "Ruy Lopez: Berlin Defense", "e4", "e5", "Nf3", "Nc6", "Bb5", "Nf6"),
        book("C67", "Ruy Lopez: Berlin Defense, Open", "e4", "e5", "Nf3", "Nc6", "Bb5", "Nf6", "O-O", "Nxe4"),
        book("C68", "Ruy Lopez: Exchange Variation", "e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Bxc6"),
        book("C70", "Ruy Lopez: Morphy Defense", "e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Ba4"),
        book("C78", "Ruy Lopez: Morphy Defense, Arkhangelsk", "e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Ba4", "Nf6", "O-O", "b5", "Bb3"),
        book("C84", "Ruy Lopez: Closed", "e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Ba4", "Nf6", "O-O", "Be7"),
        book("C88", "Ruy Lopez: Closed Main Line", "e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Ba4", "Nf6", "O-O", "Be7", "Re1", "b5", "Bb3", "O-O"),
        book("C89", "Ruy Lopez: Marshall Attack", "e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Ba4", "Nf6", "O-O", "Be7", "Re1", "b5", "Bb3", "O-O", "c3", "d5"),

        // D00-D99 Closed & Semi-Closed Games
        book("D00", "Queen's Pawn Game", "d4", "d5"),
        book("D02", "London System", "d4", "d5", "Nf3", "Nf6", "Bf4"),
        book("D02", "London System (2. Bf4)", "d4", "d5", "Bf4"),
        book("D06", "Queen's Gambit", "d4", "d5", "c4"),
        book("D07", "Queen's Gambit Declined: Chigorin", "d4", "d5", "c4", "Nc6"),
        book("D10", "Slav Defense", "d4", "d5", "c4", "c6"),
        book("D15", "Slav Defense: Main Line", "d4", "d5", "c4", "c6", "Nf3", "Nf6", "Nc3"),
        book("D20", "Queen's Gambit Accepted", "d4", "d5", "c4", "dxc4"),
        book("D30", "Queen's Gambit Declined", "d4", "d5", "c4", "e6"),
        book("D35", "Queen's Gambit Declined: Exchange", "d4", "d5", "c4", "e6", "Nc3", "Nf6", "cxd5", "exd5"),
        book("D37", "Queen's Gambit Declined: Classical", "d4", "d5", "c4", "e6", "Nc3", "Nf6", "Nf3", "Be7"),
        book("D43", "Semi-Slav Defense", "d4", "d5", "c4", "c6", "Nf3", "Nf6", "Nc3", "e6"),
        book("D80", "Grunfeld Defense", "d4", "Nf6", "c4", "g6", "Nc3", "d5"),
        book("D85", "Grunfeld Defense: Exchange Variation", "d4", "Nf6", "c4", "g6", "Nc3", "d5", "cxd5", "Nxd5", "e4", "Nxc3", "bxc3", "Bg7"),

        // E00-E99 Indian Systems
        book("E00", "Catalan Opening", "d4", "Nf6", "c4", "e6", "g3"),
        book("E12", "Queen's Indian Defense", "d4", "Nf6", "c4", "e6", "Nf3", "b6"),
        book("E20", "Nimzo-Indian Defense", "d4", "Nf6", "c4", "e6", "Nc3", "Bb4"),
        book("E32", "Nimzo-Indian Defense: Classical", "d4", "Nf6", "c4", "e6", "Nc3", "Bb4", "Qc2"),
        book("E60", "King's Indian Defense", "d4", "Nf6", "c4", "g6"),
        book("E61", "King's Indian Defense: Main Line", "d4", "Nf6", "c4", "g6", "Nc3", "Bg7"),
        book("E70", "King's Indian Defense: Normal", "d4", "Nf6", "c4", "g6", "Nc3", "Bg7", "e4", "d6"),
        book("E90", "King's Indian Defense: Classical", "d4", "Nf6", "c4", "g6", "Nc3", "Bg7", "e4", "d6", "Nf3", "O-O", "Be2", "e5")
    )

    private val prefixMap: Map<List<String>, OpeningInfo> by lazy {
        val map = LinkedHashMap<List<String>, OpeningInfo>()
        for (entry in entries) {
            val info = OpeningInfo(entry.eco, entry.name)
            map[entry.moves] = info
        }
        map
    }

    private fun normalizeSan(san: String): String =
        san.trim().trimEnd('+', '#', '!', '?').replace('0', 'O')

    /**
     * Checks if the move sequence ending at [sanHistory] (from standard start position)
     * is an exact known book line or prefix of a known book line.
     */
    fun isBookPrefix(sanHistory: List<String>, initialFen: String = ChessPosition.INITIAL_FEN): Boolean {
        if (initialFen != ChessPosition.INITIAL_FEN || sanHistory.isEmpty()) return false
        val normalized = sanHistory.map(::normalizeSan)
        return entries.any { entry ->
            entry.moves.size >= normalized.size &&
                entry.moves.subList(0, normalized.size) == normalized
        }
    }

    /**
     * Returns the deepest matching opening name & ECO code along [sanHistory].
     */
    fun findOpening(sanHistory: List<String>, initialFen: String = ChessPosition.INITIAL_FEN): OpeningInfo? {
        if (initialFen != ChessPosition.INITIAL_FEN || sanHistory.isEmpty()) return null
        val normalized = sanHistory.map(::normalizeSan)
        for (len in normalized.size downTo 1) {
            val prefix = normalized.subList(0, len)
            prefixMap[prefix]?.let { return it }
        }
        return null
    }

    private fun book(eco: String, name: String, vararg moves: String): BookEntry =
        BookEntry(moves.toList(), eco, name)
}
