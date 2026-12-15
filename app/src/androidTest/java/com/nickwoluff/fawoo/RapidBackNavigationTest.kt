package com.nickwoluff.fawoo

import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nickwoluff.fawoo.ui.navigation.BackNavigationGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RapidBackNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun repeatedBackClicksCannotEmptyTheNavigationStack() {
        lateinit var navController: NavHostController
        compose.setContent {
            navController = rememberNavController()
            val gate = remember { BackNavigationGate(debounceMillis = 500) }
            MaterialTheme {
                NavHost(navController, startDestination = "home") {
                    composable("home") {
                        Spacer(Modifier.fillMaxSize())
                    }
                    composable("detail") {
                        Button(
                            modifier = Modifier.testTag("rapid-back"),
                            onClick = {
                                repeat(20) {
                                    gate.navigateBack(
                                        nowMillis = SystemClock.elapsedRealtime(),
                                        canGoBack = navController.previousBackStackEntry != null,
                                        navigateBack = { navController.popBackStack() },
                                    )
                                }
                            },
                        ) {}
                    }
                }
            }
        }

        compose.runOnIdle { navController.navigate("detail") }
        compose.onNodeWithTag("rapid-back").performClick()
        compose.runOnIdle {
            assertEquals("home", navController.currentDestination?.route)
            assertNull(navController.previousBackStackEntry)
        }
    }
}
