package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryOwner
import com.example.data.api.HebcalApiService
import com.example.data.db.AppDatabase
import com.example.data.repository.ShabbatRepository
import com.example.ui.SettingsScreen
import com.example.ui.ShabbatScreen
import com.example.ui.ShabbatViewModel
import com.example.ui.theme.MyApplicationTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize our offline database and network repository layers
        val database = AppDatabase.getDatabase(applicationContext)
        val dao = database.shabbatEventDao()
        val apiService = HebcalApiService.create()
        val repository = ShabbatRepository(apiService, dao)
        
        // Instantiate our Viewmodel with Custom Factory
        val viewModel: ShabbatViewModel by viewModels {
            ShabbatViewModel.Factory(application, repository)
        }

        enableEdgeToEdge()
        setContent {
            val appTheme by viewModel.appTheme.collectAsState()
            val appLang by viewModel.appLang.collectAsState()

            val activity = this@MainActivity
            val languageCode = when (appLang) {
                ShabbatViewModel.LANG_HE -> "he"
                ShabbatViewModel.LANG_EN -> "en"
                else -> Locale.getDefault().language
            }
            
            val locale = Locale(languageCode)
            val configuration = Configuration(LocalConfiguration.current)
            configuration.setLocale(locale)
            val baseContext = activity.createConfigurationContext(configuration)
            val wrappedContext = LocaleContextWrapper(baseContext, activity)
            
            val layoutDirection = if (languageCode == "he") LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalContext provides wrappedContext,
                LocalConfiguration provides configuration,
                LocalLayoutDirection provides layoutDirection,
                androidx.compose.ui.platform.LocalLifecycleOwner provides activity,
                androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner provides activity,
                androidx.compose.ui.platform.LocalSavedStateRegistryOwner provides activity,
                androidx.activity.compose.LocalActivityResultRegistryOwner provides activity,
                androidx.activity.compose.LocalOnBackPressedDispatcherOwner provides activity
            ) {
                MyApplicationTheme(userTheme = appTheme) {
                    val navController = rememberNavController()

                    Scaffold(
                        modifier = Modifier.fillMaxSize()
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = "home",
                            modifier = Modifier.padding(innerPadding)
                        ) {
                            composable("home") {
                                ShabbatScreen(
                                    viewModel = viewModel,
                                    onNavigateSettings = { navController.navigate("settings") }
                                )
                            }
                            composable("settings") {
                                SettingsScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class LocaleContextWrapper(
    base: Context,
    private val activity: ComponentActivity
) : ContextWrapper(base), 
    ActivityResultRegistryOwner, 
    ViewModelStoreOwner, 
    SavedStateRegistryOwner, 
    OnBackPressedDispatcherOwner,
    LifecycleOwner {
    
    override val activityResultRegistry: ActivityResultRegistry get() = activity.activityResultRegistry
    override val viewModelStore: ViewModelStore get() = activity.viewModelStore
    override val savedStateRegistry: SavedStateRegistry get() = activity.savedStateRegistry
    override val lifecycle: Lifecycle get() = activity.lifecycle
    override val onBackPressedDispatcher: OnBackPressedDispatcher get() = activity.onBackPressedDispatcher
}

