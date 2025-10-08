package com.example.practica1

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.coroutineScope
import kotlin.system.measureTimeMillis
import androidx.lifecycle.lifecycleScope
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Surface(color = MaterialTheme.colorScheme.background) {
                DemoScreen(
                    runSequential = { n, repetitions ->
                        var result = 0
                        val elapsed = measureTimeMillis {
                            repeat(repetitions) {
                                result = longPrimeCount(n)
                            }
                        }
                        "Secuencial ($repetitions repeticiones): primes=$result en ${elapsed} ms"
                    },
                    runOnThread = { n, repetitions, onDone ->
                        Thread {
                            var result = 0
                            val start = System.currentTimeMillis()
                            val threads = mutableListOf<Thread>()
                            repeat(repetitions) {
                                val t = Thread { result = longPrimeCount(n) }
                                threads.add(t)
                                t.start()
                            }
                            threads.forEach { it.join() }
                            val elapsed = System.currentTimeMillis() - start

                            runOnUiThread {
                                onDone("Thread ($repetitions repeticiones): primes=$result en ${elapsed} ms")
                            }
                        }.start()
                    },
                    runWithCoroutines = { n, repetitions, onDone ->
                        lifecycleScope.launch(Dispatchers.Default) {
                            var result = 0
                            val start = System.currentTimeMillis()

                            coroutineScope {
                                val jobs = List(repetitions) {
                                    launch(Dispatchers.Default) {
                                        result = longPrimeCount(n)
                                    }
                                }
                                jobs.forEach { it.join() }
                            }

                            val elapsed = System.currentTimeMillis() - start

                            withContext(Dispatchers.Main) {
                                onDone("Coroutine ($repetitions repeticiones): primes=$result en ${elapsed} ms")
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DemoScreen(
    runSequential: (n: Int, repetitions: Int) -> String,
    runOnThread: (n: Int, repetitions: Int, onDone: (String) -> Unit) -> Unit,
    runWithCoroutines: (n: Int, repetitions: Int, onDone: (String) -> Unit) -> Unit
) {
    var status by remember { mutableStateOf("Listo. Elige un modo de ejecución.") }
    var isBusy by remember { mutableStateOf(false) }

    val N = 5 // Número base de repeticiones
    val multiples = listOf(1, 2, 3, 4, 5) // N, 2N, 3N, 4N, 5N
    val nPrimes = 500_000 // Ajusta según tu dispositivo

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = status, style = MaterialTheme.typography.titleMedium)

        if (isBusy) {
            CircularProgressIndicator()
        }

        Button(
            onClick = {
                isBusy = true
                status = "Ejecutando secuencial..."
                Handler(Looper.getMainLooper()).post {
                    val results = multiples.joinToString("\n") { factor ->
                        runSequential(nPrimes, N * factor)
                    }
                    isBusy = false
                    status = results
                }
            },
            enabled = !isBusy
        ) { Text("Secuencial (N,2N,3N...)") }

        Button(
            onClick = {
                isBusy = true
                status = "Ejecutando en Threads..."
                val results = mutableListOf<String>()
                fun runNext(index: Int) {
                    if (index >= multiples.size) {
                        isBusy = false
                        status = results.joinToString("\n")
                        return
                    }
                    runOnThread(nPrimes, N * multiples[index]) { msg ->
                        results.add(msg)
                        runNext(index + 1)
                    }
                }
                runNext(0)
            },
            enabled = !isBusy
        ) { Text("Concurrente: Threads (N,2N,3N...)") }

        Button(
            onClick = {
                isBusy = true
                status = "Ejecutando con Coroutines..."
                val results = mutableListOf<String>()
                fun runNext(index: Int) {
                    if (index >= multiples.size) {
                        isBusy = false
                        status = results.joinToString("\n")
                        return
                    }
                    runWithCoroutines(nPrimes, N * multiples[index]) { msg ->
                        results.add(msg)
                        runNext(index + 1)
                    }
                }
                runNext(0)
            },
            enabled = !isBusy
        ) { Text("Concurrente: Coroutines (N,2N,3N...)") }
    }
}
