package com.bomsamdi.sectiontabs.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bomsamdi.sectiontabs.SectionTabRow
import com.bomsamdi.sectiontabs.rememberSectionTabsState
import com.bomsamdi.sectiontabs.sectionedItems

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                MenuScreen()
            }
        }
    }
}

/** A restaurant menu: the case this library exists for. */
private val menu: List<Pair<String, List<String>>> = listOf(
    "Starters" to listOf(
        "Sourdough, cultured butter",
        "Beetroot, goat's cheese, walnut",
        "Smoked mackerel pâté",
    ),
    "Soups" to listOf(
        "Tomato, basil oil",
        "Wild mushroom, tarragon",
    ),
    "Mains" to listOf(
        "Pork belly, apple, celeriac",
        "Sea bass, fennel, brown butter",
        "Mushroom risotto, aged parmesan",
        "Dry-aged sirloin, bone marrow",
        "Cauliflower steak, romesco",
    ),
    "Sides" to listOf(
        "Triple-cooked chips",
        "Charred hispi cabbage",
        "Green salad, mustard dressing",
    ),
    "Desserts" to listOf(
        "Dark chocolate delice",
        "Poached pear, honey ice cream",
        "Cheese, quince, oatcakes",
    ),
    "Drinks" to listOf(
        "House red, glass",
        "House white, glass",
        "Craft lager",
        "Coffee",
        "Herbal tea",
    ),
)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MenuScreen() {
    val tabs = rememberSectionTabsState()

    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text("section_tabs") })
                // Scroll the list and the tab follows; tap a tab and the list
                // goes there. Neither one fights the other.
                SectionTabRow(tabs)
                HorizontalDivider()
            }
        },
    ) { insets ->
        LazyColumn(
            state = tabs.listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = insets.calculateTopPadding(),
                bottom = insets.calculateBottomPadding() + 48.dp,
            ),
        ) {
            tabs.sectionedItems(this) {
                menu.forEach { (title, dishes) ->
                    section(title) {
                        item(key = "header-$title") {
                            SectionHeader(title)
                        }
                        items(dishes, key = { "$title-$it" }) { dish ->
                            Dish(dish)
                        }
                    }
                }
                aside {
                    item(key = "footer") {
                        Text(
                            "Prices include service. Allergen information on request.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 8.dp),
    )
}

@Composable
private fun Dish(name: String) {
    Card(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(name, fontSize = 16.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                "£${(name.length % 9) + 6}.50",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
