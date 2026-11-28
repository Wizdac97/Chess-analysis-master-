package com.offlinechess.review.engine

import com.offlinechess.review.chess.PieceColor

object UciProtocolParser {

    fun parseInfoLine(line: String, sideToMove: PieceColor): EngineLine? {
        if (!line.startsWith("info ")) return null
        val tokens = line.trim().split(Regex("\\s+"))
        if (tokens.size < 4) return null

        var depth = 0
        var selDepth = 0
        var multiPv = 1
        var scoreType: String? = null
        var scoreValue = 0
        var isBound = false
        var wdl: WdlProbabilities? = null
        var nodes = 0L
        var nps = 0L
        var pvStart = -1

        var i = 1
        while (i < tokens.size) {
            when (tokens[i]) {
                "string" -> return null // info string messages are diagnostic only
                "depth" -> {
                    depth = tokens.getOrNull(i + 1)?.toIntOrNull() ?: depth
                    i += 2
                }
                "seldepth" -> {
                    selDepth = tokens.getOrNull(i + 1)?.toIntOrNull() ?: selDepth
                    i += 2
                }
                "multipv" -> {
                    multiPv = tokens.getOrNull(i + 1)?.toIntOrNull() ?: multiPv
                    i += 2
                }
                "nodes" -> {
                    nodes = tokens.getOrNull(i + 1)?.toLongOrNull() ?: nodes
                    i += 2
                }
                "nps" -> {
                    nps = tokens.getOrNull(i + 1)?.toLongOrNull() ?: nps
                    i += 2
                }
                "score" -> {
                    scoreType = tokens.getOrNull(i + 1)
                    scoreValue = tokens.getOrNull(i + 2)?.toIntOrNull() ?: 0
                    val maybeBound = tokens.getOrNull(i + 3)
                    if (maybeBound == "upperbound" || maybeBound == "lowerbound") {
                        isBound = true
                        i += 4
                    } else {
                        i += 3
                    }
                }
                "wdl" -> {
                    val w = tokens.getOrNull(i + 1)?.toIntOrNull()
                    val d = tokens.getOrNull(i + 2)?.toIntOrNull()
                    val l = tokens.getOrNull(i + 3)?.toIntOrNull()
                    if (w != null && d != null && l != null) {
                        wdl = if (sideToMove == PieceColor.WHITE) {
                            WdlProbabilities(w, d, l)
                        } else {
                            WdlProbabilities(l, d, w)
                        }
                    }
                    i += 4
                }
                "pv" -> {
                    pvStart = i + 1
                    break
                }
                else -> i++
            }
        }

        if (scoreType == null || isBound) return null
        val pvMoves = if (pvStart in 1 until tokens.size) {
            tokens.subList(pvStart, tokens.size).filter { it.length >= 4 }
        } else {
            emptyList()
        }
        if (pvMoves.isEmpty()) return null

        val sign = sideToMove.sign
        val scoreCpWhite = if (scoreType == "cp") scoreValue * sign else null
        val mateWhite = if (scoreType == "mate") {
            if (scoreValue == 0) {
                if (sideToMove == PieceColor.WHITE) -1 else 1
            } else {
                scoreValue * sign
            }
        } else {
            null
        }

        return EngineLine(
            multiPvIndex = multiPv.coerceAtLeast(1),
            depth = depth,
            selDepth = selDepth,
            scoreCpWhite = scoreCpWhite,
            mateWhite = mateWhite,
            wdlWhite = wdl,
            pvUci = pvMoves,
            nodes = nodes,
            nps = nps
        )
    }

    fun parseBestMove(line: String): String? {
        if (!line.startsWith("bestmove ")) return null
        val move = line.removePrefix("bestmove ").trim().split(Regex("\\s+")).firstOrNull()
        return move?.takeIf { it != "(none)" && it != "0000" }
    }
}
