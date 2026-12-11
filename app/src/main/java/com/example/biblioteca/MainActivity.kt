package com.example.biblioteca

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.biblioteca.data.local.BibliotecaDatabase
import com.example.biblioteca.data.local.session.SessionManager
import com.example.biblioteca.data.repository.BibliotecaRepository
import com.example.biblioteca.ui.navigation.BibliotecaApp
import com.example.biblioteca.ui.theme.BibliotecaTheme
import com.example.biblioteca.ui.theme.ThemeMode
import com.example.biblioteca.ui.viewmodel.BibliotecaViewModel
import com.example.biblioteca.ui.viewmodel.BibliotecaViewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: BibliotecaViewModel by viewModels {
        val repo = (application as? BibliotecaApplication)?.repository ?: run {
            val db = BibliotecaDatabase.getDatabase(applicationContext)
            val sessionManager = SessionManager(applicationContext)
            BibliotecaRepository(
                libroDao = db.libroDao(),
                prestamoDao = db.prestamoDao(),
                usuarioDao = db.usuarioDao(),
                solicitudPrestamoDao = db.solicitudPrestamoDao(),
                multaDao = db.multaDao(),
                sessionManager = sessionManager
            )
        }
        BibliotecaViewModelFactory(repo)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            enableEdgeToEdge()
        } catch (e: Exception) {
            Log.w("MainActivity", "enableEdgeToEdge no soportado en este dispositivo: ${e.message}")
        }

        setContent {
            val lifecycleOwner = this@MainActivity
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> viewModel.onAppForeground()
                        Lifecycle.Event.ON_STOP -> viewModel.onAppBackground()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val currentThemeMode by viewModel.themeMode.collectAsState()
            val usuarioActual by viewModel.usuarioActual.collectAsState()
            val darkTheme = when (currentThemeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val useDarkSystemBars = darkTheme || usuarioActual == null

            DisposableEffect(useDarkSystemBars) {
                try {
                    enableEdgeToEdge(
                        statusBarStyle = if (useDarkSystemBars) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        },
                        navigationBarStyle = if (useDarkSystemBars) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        }
                    )
                } catch (e: Exception) {
                    Log.w("MainActivity", "enableEdgeToEdge no soportado en este dispositivo: ${e.message}")
                }
                onDispose {}
            }

            BibliotecaTheme(darkTheme = darkTheme) {
                BibliotecaApp(viewModel = viewModel)
            }
        }
    }
}
