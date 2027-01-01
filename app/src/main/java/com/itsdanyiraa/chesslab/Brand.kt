package com.itsdanyiraa.chesslab

import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.bhlangonijr.chesslib.Square

val BrandPanel = Color(0xFF19102E)
val BrandViolet = Color(0xFFA855F7)
val BrandLilac = Color(0xFFC9A6FF)
val BrandWin = Color(0xFF6EE7B0)
val BrandLoss = Color(0xFFFF7A93)
private val track = Color(0xFF2C2048)

/** A piece from the app's own set; code is e.g. "WHITE_KING". */
@Composable
fun PieceImage(code: String, size: Dp) {
    val context = LocalContext.current
    val image = remember(code) {
        runCatching {
            context.assets.open("pieces/${code.take(1).lowercase()}_${code.substringAfter("_")}.png")
                .use { BitmapFactory.decodeStream(it).asImageBitmap() }
        }.getOrNull()
    }
    if (image != null) Image(image, null, Modifier.size(size))
}

@Composable
fun MiniBoard(fen: String, size: Dp) {
    val board = remember(fen) { boardOf(listOf("fen:$fen")) }
    Column(Modifier.clip(RoundedCornerShape(8.dp))) {
        for (rank in 7 downTo 0) Row {
            for (file in 0..7) Box(Modifier.size(size / 8).background(if ((rank + file) % 2 == 1) Color(0xFFDDD3F5) else Color(0xFF7D5CC6))) {
                val piece = board.getPiece(Square.squareAt(rank * 8 + file)).name
                if (piece != "NONE") PieceImage(piece, size / 8)
            }
        }
    }
}

@Composable
fun ThinBar(share: Float, tint: Color, modifier: Modifier = Modifier, fromRight: Boolean = false) =
    Box(modifier.height(6.dp).clip(RoundedCornerShape(3.dp)).background(track),
        contentAlignment = if (fromRight) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth(share.coerceIn(0f, 1f)).fillMaxHeight().background(tint))
    }

@Composable
fun AccuracyRing(percent: Int, tint: Color) = Box(Modifier.size(92.dp), contentAlignment = Alignment.Center) {
    CircularProgressIndicator({ percent / 100f }, Modifier.fillMaxSize(), color = tint, strokeWidth = 8.dp,
        trackColor = track, strokeCap = StrokeCap.Butt)
    Text("$percent%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}
