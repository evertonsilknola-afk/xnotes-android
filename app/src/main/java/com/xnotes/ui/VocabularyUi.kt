package com.xnotes.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xnotes.R
import com.xnotes.core.vocab.VocabEntry
import com.xnotes.core.vocab.Vocabulary
import com.xnotes.platform.VocabularyStore

/** What the vocabulary dialogs show. Copying and marking report here; [VocabularyHost] draws it. */
object VocabularyUi {
    /** The word waiting to be saved, or null. */
    var offered by mutableStateOf<String?>(null)
        private set

    var listOpen by mutableStateOf(false)

    /** Asks to keep [text], unless it is too long for a word or asking is turned off. */
    fun offer(context: Context, text: String) {
        if (VocabularyStore(context).ask) offered = Vocabulary.clean(text) ?: return
    }

    fun dismissOffer() {
        offered = null
    }
}

/** The save question and the vocabulary list; composed once, over everything else. */
@Composable
fun VocabularyHost() {
    VocabularyUi.offered?.let { SaveWordDialog(it) }
    if (VocabularyUi.listOpen) VocabularyScreen()
}

private fun failed(context: Context) =
    Toast.makeText(context, R.string.vocab_error, Toast.LENGTH_LONG).show()

@Composable
private fun SaveWordDialog(offered: String) {
    val context = LocalContext.current
    var word by remember(offered) { mutableStateOf(offered) }
    var meaning by remember(offered) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { VocabularyUi.dismissOffer() },
        title = { Text(stringResource(R.string.vocab_save_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(word, { word = it }, label = { Text(stringResource(R.string.vocab_word)) })
                OutlinedTextField(meaning, { meaning = it }, label = { Text(stringResource(R.string.vocab_meaning)) })
            }
        },
        confirmButton = {
            TextButton(enabled = word.isNotBlank(), onClick = {
                runCatching {
                    val store = VocabularyStore(context)
                    store.save(Vocabulary.add(store.load(), word.trim(), meaning, System.currentTimeMillis()))
                }.onFailure { failed(context) }.onSuccess { VocabularyUi.dismissOffer() }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = { VocabularyUi.dismissOffer() }) { Text(stringResource(R.string.vocab_not_now)) }
        },
    )
}

@Composable
private fun VocabularyScreen() {
    val context = LocalContext.current
    val store = remember { VocabularyStore(context) }
    val loaded = remember { runCatching { store.load() } }
    var words by remember { mutableStateOf(loaded.getOrDefault(emptyList())) }
    var ask by remember { mutableStateOf(store.ask) }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<VocabEntry?>(null) }
    var studying by remember { mutableStateOf<List<VocabEntry>?>(null) }

    LaunchedEffect(Unit) { if (loaded.isFailure) failed(context) }

    fun keep(list: List<VocabEntry>) {
        if (loaded.isFailure) return failed(context)
        runCatching { store.save(list) }.onSuccess { words = list }.onFailure { failed(context) }
    }

    Dialog(
        onDismissRequest = { if (studying != null) studying = null else VocabularyUi.listOpen = false },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.vocabulary), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { if (studying != null) studying = null else VocabularyUi.listOpen = false }) {
                        Text(stringResource(R.string.vocab_close))
                    }
                }
                val deck = studying
                if (deck != null) {
                    StudyCards(deck, onAnswer = { entry, known ->
                        keep(words.map { if (it.word == entry.word) it.copy(known = known) else it })
                    }, onDone = { studying = null })
                    return@Column
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.vocab_ask), modifier = Modifier.weight(1f))
                    Switch(ask, { ask = it; store.ask = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Words not yet learned come up; with all learned, everything is reviewed.
                    Button(enabled = words.isNotEmpty(), onClick = {
                        studying = words.filterNot { it.known }.ifEmpty { words }.shuffled()
                    }) { Text(stringResource(R.string.vocab_study)) }
                    TextButton(enabled = words.isNotEmpty(), onClick = {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, Vocabulary.export(words))
                        runCatching { context.startActivity(Intent.createChooser(send, null)) }
                    }) { Text(stringResource(R.string.vocab_export)) }
                }
                OutlinedTextField(query, { query = it }, label = { Text(stringResource(R.string.vocab_search)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (words.isEmpty()) Text(stringResource(R.string.vocab_empty), Modifier.padding(top = 24.dp))
                LazyColumn(Modifier.weight(1f)) {
                    val shown = words.filter { it.word.contains(query, true) || it.meaning.contains(query, true) }
                    items(shown, key = { it.word }) { e ->
                        Column(Modifier.fillMaxWidth().clickable { editing = e }.padding(vertical = 12.dp)) {
                            Text(if (e.known) "✓ ${e.word}" else e.word, style = MaterialTheme.typography.titleMedium)
                            if (e.meaning.isNotEmpty()) Text(e.meaning, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    editing?.let { entry ->
        var meaning by remember(entry) { mutableStateOf(entry.meaning) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(entry.word) },
            text = { OutlinedTextField(meaning, { meaning = it }, label = { Text(stringResource(R.string.vocab_meaning)) }) },
            confirmButton = {
                TextButton(onClick = {
                    keep(words.map { if (it.word == entry.word) it.copy(meaning = meaning.trim()) else it })
                    editing = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    keep(words.filterNot { it.word == entry.word })
                    editing = null
                }) { Text(stringResource(R.string.delete)) }
            },
        )
    }
}

@Composable
private fun StudyCards(deck: List<VocabEntry>, onAnswer: (VocabEntry, Boolean) -> Unit, onDone: () -> Unit) {
    var index by remember(deck) { mutableStateOf(0) }
    var flipped by remember(deck) { mutableStateOf(false) }
    val entry = deck.getOrNull(index)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        if (entry == null) {
            Text(stringResource(R.string.vocab_done))
            Button(onClick = onDone) { Text(stringResource(R.string.vocab_close)) }
            return@Column
        }
        fun answer(known: Boolean) {
            onAnswer(entry, known)
            flipped = false
            index++
        }
        Text("${index + 1} / ${deck.size}")
        Spacer(Modifier.height(24.dp))
        Text(entry.word, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        if (!flipped) {
            Button(onClick = { flipped = true }) { Text(stringResource(R.string.vocab_reveal)) }
        } else {
            Text(entry.meaning.ifEmpty { stringResource(R.string.vocab_no_meaning) }, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TextButton(onClick = { answer(false) }) { Text(stringResource(R.string.vocab_again)) }
                Button(onClick = { answer(true) }) { Text(stringResource(R.string.vocab_known)) }
            }
        }
    }
}
