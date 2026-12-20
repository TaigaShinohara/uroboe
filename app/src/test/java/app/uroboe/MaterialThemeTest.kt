package app.uroboe

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MaterialThemeTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun standardTypographyShapesAndStaticSchemes() {
        rule.setContent {
            UroboeTheme(darkTheme = false, dynamicColor = false) {
                assertEquals(Typography().bodyLarge, MaterialTheme.typography.bodyLarge)
                assertEquals(Shapes().medium, MaterialTheme.shapes.medium)
                assertEquals(lightColorScheme().primary, MaterialTheme.colorScheme.primary)
                UroboeTheme(darkTheme = true, dynamicColor = false) {
                    assertEquals(darkColorScheme().surface, MaterialTheme.colorScheme.surface)
                }
                assertEquals(lightColorScheme().surface, MaterialTheme.colorScheme.surface)
            }
        }
    }

    @Test
    fun followsSystemColorsByDefault() {
        val light = dynamicLightColorScheme(rule.activity)
        val dark = dynamicDarkColorScheme(rule.activity)
        rule.setContent {
            UroboeTheme(darkTheme = false) {
                assertEquals(light.primary, MaterialTheme.colorScheme.primary)
                assertEquals(light.surface, MaterialTheme.colorScheme.surface)
            }
            UroboeTheme(darkTheme = true) {
                assertEquals(dark.primary, MaterialTheme.colorScheme.primary)
                assertEquals(dark.surface, MaterialTheme.colorScheme.surface)
            }
        }
    }
}
