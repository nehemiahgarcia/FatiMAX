/* While this template provides a good starting point for using Wear Compose, you can always
 * take a look at https://github.com/android/wear-os-samples/tree/main/ComposeStarter to find the
 * most up to date changes to the libraries and their usages.
 */

package com.example.flappymax.presentation

import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.media.SoundPool
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.flappymax.R
import kotlinx.coroutines.isActive
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var screen by remember { mutableStateOf(Screen.Start) }
                when (screen) {
                    Screen.Start -> StartScreen(onPlay = { screen = Screen.Game })
                    Screen.Game -> FlappyMaxGame()
                }
            }
        }
    }
}

enum class Screen { Start, Game }


enum class GameState { Ready, Playing, Dead }
private data class Pipe(var x: Float, val gapY: Float, val gapH: Float, val width: Float)


@Composable
fun FlappyMaxGame() {
    val context = LocalContext.current
    val vibrator = remember { context.getSystemService(Vibrator::class.java) }

    // --- Looping background (OLFU night) ---
    val bgImage: ImageBitmap = ImageBitmap.imageResource(id = R.drawable.olfu)
    var bgOffsetX by remember { mutableFloatStateOf(0f) }
    var bgWidthScaled by remember { mutableIntStateOf(0) }
    val bgScrollSpeed = 35f // px per second (parallax, slower than pipes)
    val birdBitmap: ImageBitmap = ImageBitmap.imageResource(id = R.drawable.max)

    val soundPool = remember {
        SoundPool.Builder().setMaxStreams(4).build()
    }
    val flapSound = remember { soundPool.load(context, R.raw.sfx_wing, 1) }
    val pointSound = remember { soundPool.load(context, R.raw.sfx_point, 1) }
    val dieSound = remember { soundPool.load(context, R.raw.sfx_die, 1) }
    val swooshSound = remember { soundPool.load(context, R.raw.sfx_swooshing, 1) }
    var lastFlapAt by remember { mutableStateOf(0L) }

    // World tuning (px & px/s units)
    var gravity by remember { mutableFloatStateOf(1400f) }
    var flapVelocity by remember { mutableFloatStateOf(-520f) }
    val pipeSpeed = 260f
    val pipeWidth = 48f
    val gapHeight = 160f
    val pipeSpacing = 260f

    // Player (placeholder circle; swap with sprite later)
    var birdY by remember { mutableFloatStateOf(0f) }
    var birdVY by remember { mutableFloatStateOf(0f) }
    val birdR = 16f

    // Pipes & state
    val pipes = remember { mutableStateListOf<Pipe>() }
    var gameState by remember { mutableStateOf(GameState.Ready) }
    var isAlive by remember { mutableStateOf(false) }
    var highScore by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }

    var worldW by remember { mutableFloatStateOf(0f) }
    var worldH by remember { mutableFloatStateOf(0f) }

    fun resetGame() {
        pipes.clear()
        score = 0
        birdVY = 0f
        birdY = if (worldH > 0f) worldH * 0.5f else birdR * 6
        gameState = GameState.Ready
        isAlive = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B132B))
            .pointerInput(isAlive) {
                detectTapGestures {
                    when (gameState) {
                        GameState.Ready -> { // first tap starts
                            gameState = GameState.Playing
                            isAlive = true
                            birdVY = flapVelocity
                            soundPool.play(swooshSound, 1f, 1f, 1, 0, 1f)
                        }
                        GameState.Playing -> { // flap
                            birdVY = flapVelocity
                            val now = System.nanoTime()
                            if (now - lastFlapAt > 120_000_000L) { // 120ms minimum gap
                                soundPool.play(flapSound, 1f, 1f, 1, 0, 1f)
                                lastFlapAt = now
                            }
                        }
                        GameState.Dead -> { // tap anywhere also restarts
                            resetGame()
                        }
                    }
                }
            },
        contentAlignment = Alignment.TopCenter
    ) {

        // Game loop (~60 fps)
        LaunchedEffect(Unit) {
            var lastNanos = 0L
            while (isActive) {
                val nowNanos = withFrameNanos { it } // wait for next frame
                if (lastNanos == 0L) { lastNanos = nowNanos; continue }
                val dt = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = nowNanos

                // parallax background scroll
                if (worldH > 0f && bgImage.width > 0) {
                    val widthScaled = if (bgWidthScaled > 0) bgWidthScaled.toFloat()
                                      else (bgImage.width * (worldH / bgImage.height))
                    bgOffsetX -= bgScrollSpeed * dt
                    if (bgOffsetX <= -widthScaled) bgOffsetX += widthScaled
                }

                if (isAlive && worldH > 0f) {
                    // physics
                    birdVY += gravity * dt
                    birdY += birdVY * dt

                    // move pipes
                    for (p in pipes) p.x -= pipeSpeed * dt

                    // spawn pipes (first pipe on-screen, next off-screen)
                    if (pipes.isEmpty() && worldW > 0f) {
                        val gapY = (birdR * 4 + Math.random().toFloat() * (worldH - gapHeight - birdR * 8))
                        pipes.add(Pipe(worldW * 0.9f, gapY, gapHeight, pipeWidth))
                    } else if (worldW > 0f && (pipes.last().x < worldW - pipeSpacing)) {
                        val gapY = (birdR * 4 + Math.random().toFloat() * (worldH - gapHeight - birdR * 8))
                        pipes.add(Pipe(worldW + pipeWidth, gapY, gapHeight, pipeWidth))
                    }

                    // limit number of pipes to keep memory/CPU low
                    while (pipes.size > 6) {
                        pipes.removeAt(0)
                    }

                    // remove off-screen & update score
                    if (pipes.isNotEmpty() && pipes.first().x + pipeWidth < 0) {
                        pipes.removeAt(0)
                        score++
                        soundPool.play(pointSound, 1f, 1f, 1, 0, 1f)
                    }

                    // collisions
                    val birdX = worldW * 0.3f
                    val birdRect = Rect(Offset(birdX - birdR, birdY - birdR), Size(birdR * 2, birdR * 2))
                    if (birdY - birdR < 0 || birdY + birdR > worldH) {
                        boom(vibrator)
                        soundPool.play(dieSound, 1f, 1f, 1, 0, 1f)
                        isAlive = false
                        gameState = GameState.Dead
                        highScore = max(highScore, score)
                    } else {
                        for (p in pipes) {
                            val topRect = Rect(Offset(p.x, 0f), Size(p.width, max(0f, p.gapY - p.gapH / 2)))
                            val botRect = Rect(Offset(p.x, min(worldH, p.gapY + p.gapH / 2)),
                                               Size(p.width, max(0f, worldH - (p.gapY + p.gapH / 2))))
                            if (rectsOverlap(birdRect, topRect) || rectsOverlap(birdRect, botRect)) {
                                boom(vibrator)
                                soundPool.play(dieSound, 1f, 1f, 1, 0, 1f)
                                isAlive = false
                                gameState = GameState.Dead
                                highScore = max(highScore, score)
                                break
                            }
                        }
                    }
                } else {
                    // clamp if dead
                    birdY = birdY.coerceIn(birdR, max(1f, worldH - birdR))
                }
            }
        }

        // Render
        Canvas(Modifier.fillMaxSize()) {
            if (bgWidthScaled == 0) {
                val bgScale = size.height / bgImage.height
                bgWidthScaled = (bgImage.width * bgScale).toInt()
            }
            val bgDstHeight = size.height.toInt()
            val x0 = bgOffsetX.roundToInt()
            drawImage(
                image = bgImage,
                dstOffset = IntOffset(x0, 0),
                dstSize = IntSize(bgWidthScaled, bgDstHeight),
                filterQuality = FilterQuality.None
            )
            drawImage(
                image = bgImage,
                dstOffset = IntOffset(x0 + bgWidthScaled, 0),
                dstSize = IntSize(bgWidthScaled, bgDstHeight),
                filterQuality = FilterQuality.None
            )

            worldW = size.width
            worldH = size.height
            if (birdY == 0f) birdY = size.height * 0.5f

            // pipes
            pipes.forEach { p ->
                drawRect(
                    color = Color(0xFF5BC0BE),
                    topLeft = Offset(p.x, 0f),
                    size = Size(p.width, max(0f, p.gapY - p.gapH / 2))
                )
                drawRect(
                    color = Color(0xFF5BC0BE),
                    topLeft = Offset(p.x, min(size.height, p.gapY + p.gapH / 2)),
                    size = Size(p.width, max(0f, size.height - (p.gapY + p.gapH / 2)))
                )
            }

            // bird
            val birdX = size.width * 0.3f

            // Crop to upper half (chest up)
            val cropHeight = birdBitmap.height / 2
            val spriteWidth = birdBitmap.width
            val spriteHeight = cropHeight

            // Final display size scaled relative to birdR
            val scaleFactor = 5 // adjust as needed
            val spriteSize = IntSize((birdR * scaleFactor).toInt(), (birdR * scaleFactor).toInt())

            drawImage(
                image = birdBitmap,
                srcOffset = IntOffset(0, 0),
                srcSize = IntSize(spriteWidth, spriteHeight),
                dstOffset = IntOffset(
                    (birdX - spriteSize.width / 2).toInt(),
                    (birdY - spriteSize.height / 2).toInt()
                ),
                dstSize = spriteSize
            )
        }

        when (gameState) {
            GameState.Ready -> {
                Text(
                    text = "Tap to Start",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(8.dp)
                )
            }
            GameState.Playing -> {
                // Top-center score pill
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .background(Color(0x66000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Score: $score   High: $highScore",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            GameState.Dead -> {
                // Dim background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xAA000000))
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Game Over",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Score: $score",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "High: $highScore",
                        color = Color(0xFFB0E1FF),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Chip(
                        onClick = { resetGame() },
                        label = {
                            Text(
                                text = "Play Again",
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        colors = ChipDefaults.primaryChipColors(),
                        modifier = Modifier.fillMaxWidth(0.5f)
                    )
                }
            }
        }
    }
}

private fun boom(vibrator: Vibrator?) {
    vibrator?.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
}

private fun rectsOverlap(a: Rect, b: Rect): Boolean {
    return a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top
}

@Composable
fun StartScreen(onPlay: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {

        Image(
            painter = painterResource(id = R.drawable.olfu),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .blur(6.dp),
            contentScale = ContentScale.Crop
        )

        // Dark scrim to improve title contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x66000000))
        )

        // Foreground UI (no BoxWithConstraints to avoid lint warning)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Title logo image (centered, no side character)
            Image(
                painter = painterResource(id = R.drawable.fatimax),
                contentDescription = "fatiMAX",
                modifier = Modifier
                    .fillMaxWidth(0.7f)   // responsive width based on screen
                    .widthIn(max = 200.dp) // but cap to 200dp max
            )

            // Push the Play button to the lower area so it doesn't get cropped
            Spacer(modifier = Modifier.weight(1f))

            // Play button styled closer to game palette
            Chip(
                onClick = { onPlay() },
                label = {
                    Text(
                        text = "Play",
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF2F2F2F)
                    )
                },
                colors = ChipDefaults.chipColors(
                    backgroundColor = Color(0xFFF7F6E8)
                ),
                modifier = Modifier
                    .fillMaxWidth(0.4f)
                    .border(
                        width = 2.dp,
                        color = Color(0xFF3A2D2D),
                        shape = RoundedCornerShape(18.dp)
                    )
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}