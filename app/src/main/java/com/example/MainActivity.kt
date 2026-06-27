package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class Player { X, O }
enum class GameMode { AI, TWO_PLAYER }
enum class GameStatus { IN_PROGRESS, WON, DRAW }

data class GameState(
  val board: List<Player?> = List(9) { null },
  val currentPlayer: Player = Player.X,
  val gameMode: GameMode = GameMode.AI,
  val status: GameStatus = GameStatus.IN_PROGRESS,
  val winner: Player? = null,
  val winningLine: List<Int>? = null,
  val scoreX: Int = 0,
  val scoreO: Int = 0,
  val isBotThinking: Boolean = false
)

class TicTacToeViewModel : ViewModel() {
  private val _state = MutableStateFlow(GameState())
  val state: StateFlow<GameState> = _state.asStateFlow()

  private val winningCombinations = listOf(
    listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), // Rows
    listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8), // Columns
    listOf(0, 4, 8), listOf(2, 4, 6)                   // Diagonals
  )

  fun onCellClicked(index: Int) {
    val currentState = _state.value
    if (currentState.status != GameStatus.IN_PROGRESS || 
        currentState.board[index] != null || 
        currentState.isBotThinking) {
      return
    }

    makeMove(index, currentState.currentPlayer)
  }

  private fun makeMove(index: Int, player: Player) {
    val newBoard = _state.value.board.toMutableList()
    newBoard[index] = player

    val winningCombo = checkWinner(newBoard)
    if (winningCombo != null) {
      val winner = player
      _state.update {
        it.copy(
          board = newBoard,
          status = GameStatus.WON,
          winner = winner,
          winningLine = winningCombo,
          scoreX = if (winner == Player.X) it.scoreX + 1 else it.scoreX,
          scoreO = if (winner == Player.O) it.scoreO + 1 else it.scoreO
        )
      }
    } else if (newBoard.all { it != null }) {
      _state.update {
        it.copy(board = newBoard, status = GameStatus.DRAW)
      }
    } else {
      val nextPlayer = if (player == Player.X) Player.O else Player.X
      _state.update {
        it.copy(board = newBoard, currentPlayer = nextPlayer)
      }

      // Trigger AI move if needed
      if (_state.value.gameMode == GameMode.AI && nextPlayer == Player.O) {
        triggerBotMove()
      }
    }
  }

  private fun triggerBotMove() {
    viewModelScope.launch {
      _state.update { it.copy(isBotThinking = true) }
      delay(400) // Natural thinking pause

      val currentBoard = _state.value.board
      if (_state.value.status == GameStatus.IN_PROGRESS) {
        val botMove = findBestMove(currentBoard)
        if (botMove != -1) {
          _state.update { it.copy(isBotThinking = false) }
          makeMove(botMove, Player.O)
        }
      }
    }
  }

  private fun findBestMove(board: List<Player?>): Int {
    val emptyIndices = board.mapIndexedNotNull { i, p -> if (p == null) i else null }
    if (emptyIndices.isEmpty()) return -1

    // 1. Can bot win immediately?
    for (idx in emptyIndices) {
      val testBoard = board.toMutableList()
      testBoard[idx] = Player.O
      if (checkWinner(testBoard) != null) return idx
    }

    // 2. Must block X from winning?
    for (idx in emptyIndices) {
      val testBoard = board.toMutableList()
      testBoard[idx] = Player.X
      if (checkWinner(testBoard) != null) return idx
    }

    // 3. Take center if free
    if (4 in emptyIndices) return 4

    // 4. Take random corner
    val corners = listOf(0, 2, 6, 8).filter { it in emptyIndices }
    if (corners.isNotEmpty()) return corners.random()

    // 5. Random remaining
    return emptyIndices.random()
  }

  private fun checkWinner(board: List<Player?>): List<Int>? {
    for (combo in winningCombinations) {
      val (a, b, c) = combo
      if (board[a] != null && board[a] == board[b] && board[a] == board[c]) {
        return combo
      }
    }
    return null
  }

  fun setGameMode(mode: GameMode) {
    if (_state.value.gameMode == mode) return
    _state.update {
      GameState(
        gameMode = mode,
        scoreX = 0,
        scoreO = 0
      )
    }
  }

  fun playAgain() {
    val current = _state.value
    _state.update {
      GameState(
        gameMode = current.gameMode,
        scoreX = current.scoreX,
        scoreO = current.scoreO,
        currentPlayer = Player.X
      )
    }
  }

  fun resetScores() {
    val current = _state.value
    _state.update {
      GameState(gameMode = current.gameMode)
    }
  }
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MyApplicationTheme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background
        ) {
          TicTacToeScreen()
        }
      }
    }
  }
}

@Composable
fun TicTacToeScreen(viewModel: TicTacToeViewModel = androidx.lifecycle.viewmodel.compose.viewModel()) {
  val state by viewModel.state.collectAsState()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .systemBarsPadding()
      .padding(horizontal = 20.dp, vertical = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.SpaceBetween
  ) {
    // Top Bar & Title
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = stringResource(R.string.title_game),
        style = MaterialTheme.typography.headlineMedium.copy(
          fontWeight = FontWeight.Bold,
          letterSpacing = 1.sp
        ),
        color = MaterialTheme.colorScheme.onBackground
      )
      Spacer(modifier = Modifier.height(12.dp))
      
      // Game Mode Switch Chips
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("mode_selector")
      ) {
        FilterChip(
          selected = state.gameMode == GameMode.AI,
          onClick = { viewModel.setGameMode(GameMode.AI) },
          label = { Text(stringResource(R.string.mode_ai), fontWeight = FontWeight.SemiBold) },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
            selectedLabelColor = MaterialTheme.colorScheme.primary
          ),
          border = FilterChipDefaults.filterChipBorder(
            borderColor = MaterialTheme.colorScheme.surfaceVariant,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
            enabled = true,
            selected = state.gameMode == GameMode.AI
          ),
          modifier = Modifier.testTag("mode_ai")
        )

        FilterChip(
          selected = state.gameMode == GameMode.TWO_PLAYER,
          onClick = { viewModel.setGameMode(GameMode.TWO_PLAYER) },
          label = { Text(stringResource(R.string.mode_two_player), fontWeight = FontWeight.SemiBold) },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
            selectedLabelColor = MaterialTheme.colorScheme.secondary
          ),
          border = FilterChipDefaults.filterChipBorder(
            borderColor = MaterialTheme.colorScheme.surfaceVariant,
            selectedBorderColor = MaterialTheme.colorScheme.secondary,
            enabled = true,
            selected = state.gameMode == GameMode.TWO_PLAYER
          ),
          modifier = Modifier.testTag("mode_two_player")
        )
      }
    }

    // Scoreboard
    ScoreboardSection(state = state)

    // Turn / Winner Banner
    StatusBanner(state = state)

    // 3x3 Grid Board
    GameBoard(state = state, onCellClick = viewModel::onCellClicked)

    // Action Buttons
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      AnimatedVisibility(visible = state.status != GameStatus.IN_PROGRESS) {
        Button(
          onClick = viewModel::playAgain,
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("play_again_button"),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
          Text(
            text = stringResource(R.string.btn_play_again),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }

      OutlinedButton(
        onClick = viewModel::resetScores,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("reset_scores_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
      ) {
        Text(text = stringResource(R.string.btn_reset_scores), fontWeight = FontWeight.Medium)
      }
    }
  }
}

@Composable
fun ScoreboardSection(state: GameState) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // Player X Card (Cyan)
    PlayerScoreCard(
      title = stringResource(R.string.player_x),
      score = state.scoreX,
      color = NeonCyan,
      isActive = state.status == GameStatus.IN_PROGRESS && state.currentPlayer == Player.X,
      modifier = Modifier.weight(1f)
    )

    // Player O / Bot Card (Coral)
    val oTitle = if (state.gameMode == GameMode.AI) stringResource(R.string.bot_o) else stringResource(R.string.player_o)
    PlayerScoreCard(
      title = oTitle,
      score = state.scoreO,
      color = NeonCoral,
      isActive = state.status == GameStatus.IN_PROGRESS && state.currentPlayer == Player.O,
      modifier = Modifier.weight(1f)
    )
  }
}

@Composable
fun PlayerScoreCard(
  title: String,
  score: Int,
  color: Color,
  isActive: Boolean,
  modifier: Modifier = Modifier
) {
  val borderAlpha by animateFloatAsState(if (isActive) 1f else 0.15f, label = "border")
  
  Card(
    modifier = modifier.height(84.dp),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = androidx.compose.foundation.BorderStroke(2.dp, color.copy(alpha = borderAlpha))
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = if (isActive) color else MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = score.toString(),
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
        color = MaterialTheme.colorScheme.onSurface
      )
    }
  }
}

@Composable
fun StatusBanner(state: GameState) {
  val statusText = when (state.status) {
    GameStatus.WON -> {
      when (state.winner) {
        Player.X -> stringResource(R.string.win_x)
        Player.O -> if (state.gameMode == GameMode.AI) stringResource(R.string.win_bot) else stringResource(R.string.win_o)
        null -> ""
      }
    }
    GameStatus.DRAW -> stringResource(R.string.draw)
    GameStatus.IN_PROGRESS -> {
      if (state.isBotThinking) stringResource(R.string.turn_bot)
      else if (state.currentPlayer == Player.X) stringResource(R.string.turn_x)
      else stringResource(R.string.turn_o)
    }
  }

  val badgeColor = when (state.status) {
    GameStatus.WON -> if (state.winner == Player.X) NeonCyan else NeonCoral
    GameStatus.DRAW -> MaterialTheme.colorScheme.surfaceVariant
    GameStatus.IN_PROGRESS -> MaterialTheme.colorScheme.surface
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(badgeColor.copy(alpha = if (state.status == GameStatus.IN_PROGRESS) 0.5f else 0.2f))
      .padding(vertical = 12.dp, horizontal = 16.dp),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = statusText,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = if (state.status == GameStatus.WON) badgeColor else MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center
    )
  }
}

@Composable
fun GameBoard(
  state: GameState,
  onCellClick: (Int) -> Unit
) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .aspectRatio(1f)
      .clip(RoundedCornerShape(24.dp))
      .background(MaterialTheme.colorScheme.surface)
      .padding(12.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      for (row in 0 until 3) {
        Row(
          modifier = Modifier.weight(1f),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          for (col in 0 until 3) {
            val index = row * 3 + col
            val player = state.board[index]
            val isWinningCell = state.winningLine?.contains(index) == true

            BoardCell(
              player = player,
              isWinningCell = isWinningCell,
              onClick = { onCellClick(index) },
              modifier = Modifier
                .weight(1f)
                .testTag("cell_$index")
            )
          }
        }
      }
    }
  }
}

@Composable
fun BoardCell(
  player: Player?,
  isWinningCell: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val backgroundColor = when {
    isWinningCell && player == Player.X -> NeonCyan.copy(alpha = 0.25f)
    isWinningCell && player == Player.O -> NeonCoral.copy(alpha = 0.25f)
    else -> MaterialTheme.colorScheme.background
  }

  val borderColor = when {
    isWinningCell && player == Player.X -> NeonCyan
    isWinningCell && player == Player.O -> NeonCoral
    else -> Color.Transparent
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .clip(RoundedCornerShape(16.dp))
      .background(backgroundColor)
      .border(if (isWinningCell) 2.dp else 0.dp, borderColor, RoundedCornerShape(16.dp))
      .clickable(enabled = player == null, onClick = onClick),
    contentAlignment = Alignment.Center
  ) {
    AnimatedVisibility(
      visible = player != null,
      enter = scaleIn(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn()
    ) {
      if (player == Player.X) {
        Text(
          text = "X",
          style = MaterialTheme.typography.displayLarge.copy(
            fontWeight = FontWeight.Black,
            fontSize = 54.sp
          ),
          color = NeonCyan
        )
      } else if (player == Player.O) {
        Text(
          text = "O",
          style = MaterialTheme.typography.displayLarge.copy(
            fontWeight = FontWeight.Black,
            fontSize = 54.sp
          ),
          color = NeonCoral
        )
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
fun TicTacToePreview() {
  MyApplicationTheme {
    TicTacToeScreen()
  }
}

