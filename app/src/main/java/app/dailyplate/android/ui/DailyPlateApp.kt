package app.dailyplate.android.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import android.provider.OpenableColumns
import app.dailyplate.android.data.DailyPlateRepository
import app.dailyplate.android.data.CsvInspection
import app.dailyplate.android.data.CsvImportResult
import app.dailyplate.android.data.DiaryEntryEntity
import app.dailyplate.android.data.FoodEntity
import app.dailyplate.android.data.RecipeEntity
import app.dailyplate.android.data.RecipeIngredientEntity
import app.dailyplate.android.data.TargetEntity
import app.dailyplate.android.data.toDomain
import app.dailyplate.android.data.exportDiaryCsv
import app.dailyplate.android.data.exportFoodsCsv
import app.dailyplate.android.data.exportRecipesCsv
import app.dailyplate.android.data.importCsv
import app.dailyplate.android.data.inspectCsv
import app.dailyplate.android.domain.Basis
import app.dailyplate.android.domain.DiaryEntry
import app.dailyplate.android.domain.Food
import app.dailyplate.android.domain.Nutrients
import app.dailyplate.android.domain.RecipeDraft
import app.dailyplate.android.domain.calculateRecipe
import app.dailyplate.android.domain.targetProgressPercent
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.launch

private val nutrientFields = listOf(
    "calories" to "Calories", "fat" to "Fat", "saturatedFat" to "Saturated fat",
    "carbohydrates" to "Carbohydrates", "sugars" to "Sugars", "protein" to "Protein",
    "fiber" to "Fibre", "omega3" to "Omega 3", "omega6" to "Omega 6",
)

@Composable
fun DailyPlateApp(repository: DailyPlateRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val destinations = listOf("Diary", "Foods", "Calendar", "Settings")
    var selected by rememberSaveable { mutableStateOf("Diary") }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var showEntry by rememberSaveable { mutableStateOf(false) }
    var showFood by rememberSaveable { mutableStateOf(false) }
    var showRecipe by rememberSaveable { mutableStateOf(false) }
    var editingFoodId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingEntry by remember { mutableStateOf<DiaryEntryEntity?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var pendingExport by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }
    var importFallbackDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var importPreview by remember { mutableStateOf<CsvInspection?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    var importResult by remember { mutableStateOf<CsvImportResult?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(pendingExport) }
                ?: error("Unable to open the selected file.")
        }.onFailure { importError = "Could not export CSV: ${it.message}" }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val fileName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else "" }.orEmpty()
            importFallbackDate = Regex("diary-(\\d{4}-\\d{2}-\\d{2})", RegexOption.IGNORE_CASE)
                .find(fileName)?.groupValues?.get(1)?.takeIf { runCatching { LocalDate.parse(it) }.isSuccess }
                ?: LocalDate.now().toString()
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Unable to read the selected file.")
        }.onSuccess { text ->
            importText = text
            runCatching { inspectCsv(text) }.onSuccess { importPreview = it; importError = null }
                .onFailure { importPreview = null; importError = it.message ?: "Unsupported CSV." }
        }.onFailure { importError = "Could not read CSV: ${it.message}" }
    }

    fun startExport(name: String, contents: String) {
        pendingExport = contents
        exportLauncher.launch(name)
    }

    val foods by repository.foods().collectAsState(initial = emptyList())
    val entries by repository.diary(date).collectAsState(initial = emptyList())
    val dates by repository.diaryDates().collectAsState(initial = emptyList())
    val recipes by repository.recipes().collectAsState(initial = emptyList())
    val targets by repository.targets().collectAsState(initial = emptyList())

    LaunchedEffect(Unit) { repository.seedFromAssets(context) }
    MaterialTheme {
        Scaffold(
            topBar = { Text("Daily Plate", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) },
            bottomBar = {
                NavigationBar {
                    destinations.forEach { destination ->
                        NavigationBarItem(
                            selected = selected == destination,
                            onClick = { selected = destination },
                            icon = { Text(destination.take(1)) },
                            label = { Text(destination) },
                        )
                    }
                }
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                when (selected) {
                    "Diary" -> DiaryScreen(
                        date = date, entries = entries, targets = targets,
                        onPrevious = { date = LocalDate.parse(date).minusDays(1).toString() },
                        onNext = { date = LocalDate.parse(date).plusDays(1).toString() },
                        onAdd = { showEntry = true },
                        onEdit = { editingEntry = it },
                        onDelete = { id -> pendingDeleteId = id },
                    )
                    "Foods" -> CatalogueScreen(
                        foods = foods, recipes = recipes, onAddFood = { editingFoodId = null; showFood = true },
                        onAddRecipe = { showRecipe = true },
                        onArchiveFood = { id -> scope.launch { repository.archiveFood(id) } },
                        onEditFood = { id -> editingFoodId = id; showFood = true },
                    )
                    "Calendar" -> CalendarScreen(dates, onSelect = { date = it; selected = "Diary" })
                    else -> SettingsScreen(targets, onSave = { key, amount ->
                        scope.launch { if (amount.isBlank()) repository.deleteTarget(key) else repository.saveTarget(TargetEntity(key, amount)) }
                    }, onExportFoods = {
                        scope.launch { startExport("dailyplate-foods.csv", exportFoodsCsv(repository.allFoods())) }
                    }, onExportDiary = {
                        scope.launch { startExport("dailyplate-diary.csv", exportDiaryCsv(repository.allDiaryEntries())) }
                    }, onExportRecipes = {
                        scope.launch { startExport("dailyplate-recipes.csv", exportRecipesCsv(
                            repository.allRecipes(), repository.allRecipeIngredients(), repository.allFoods(),
                        )) }
                    }, onImport = { importLauncher.launch(arrayOf("text/*", "application/vnd.ms-excel")) })
                }
            }
        }
    }

    if (showEntry) AddEntryDialog(foods, recipes, date, onDismiss = { showEntry = false }) { food, meal, amount ->
        val entry = DiaryEntry.fromFood(UUID.randomUUID().toString(), date, meal, food, amount)
        scope.launch { repository.saveEntry(entry.toEntity()) }
        showEntry = false
    }
    if (showFood) FoodEditorDialog(
        foods.firstOrNull { it.id == editingFoodId },
        foods,
        onDismiss = { showFood = false; editingFoodId = null },
    ) { food ->
        scope.launch { repository.saveFood(food.toEntity()) }
        showFood = false; editingFoodId = null
    }
    if (showRecipe) RecipeEditorDialog(foods, recipes, onDismiss = { showRecipe = false }) { name, yield, ingredients ->
        scope.launch {
            val preview = calculateRecipe(RecipeDraft(name, yield, ingredients.map { it.first to it.second }))
            val recipeId = UUID.randomUUID().toString()
            repository.saveRecipe(
                RecipeEntity(recipeId, name, yield.toPlainString(), nutrientsPer100g = preview.perHundredGrams),
                ingredients.mapIndexed { index, pair -> RecipeIngredientEntity(recipeId, index, pair.first.id, pair.second.toPlainString()) },
            )
        }
        showRecipe = false
    }
    editingEntry?.let { entry ->
        EditEntryDialog(entry, onDismiss = { editingEntry = null }) { amount ->
            scope.launch { repository.saveEntry(entry.copy(amount = amount.toPlainString())) }
            editingEntry = null
        }
    }
    pendingDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Delete this diary entry?") },
            text = { Text("This removes the entry from the selected day.") },
            confirmButton = { TextButton(onClick = {
                scope.launch { repository.deleteEntry(id) }
                pendingDeleteId = null
            }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { pendingDeleteId = null }) { Text("Cancel") } },
        )
    }
    importError?.let { message ->
        AlertDialog(onDismissRequest = { importError = null }, title = { Text("CSV") }, text = { Text(message) },
            confirmButton = { TextButton(onClick = { importError = null }) { Text("OK") } })
    }
    importResult?.let { result ->
        AlertDialog(onDismissRequest = { importResult = null }, title = { Text("Import complete") },
            text = { Text("Added ${result.added}; skipped ${result.skipped}. ${result.errors.take(3).joinToString(" ")}") },
            confirmButton = { TextButton(onClick = { importResult = null }) { Text("OK") } })
    }
    importPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { importPreview = null },
            title = { Text("Import ${preview.kind.name.lowercase()}") },
            text = {
                val examples = preview.records.take(5).joinToString("\n") { row -> row.take(4).joinToString(" · ") }
                val issues = preview.errors.take(5).joinToString("\n")
                Text("${preview.validCount} valid of ${preview.rowCount} rows.\n$examples\n$issues")
            },
            confirmButton = { TextButton(onClick = {
                val text = importText
                scope.launch { importResult = runCatching { importCsv(repository, text, importFallbackDate) }
                    .getOrElse { CsvImportResult(0, preview.rowCount, listOf(it.message ?: "Import failed")) } }
                importPreview = null
            }) { Text("Import") } },
            dismissButton = { TextButton(onClick = { importPreview = null }) { Text("Cancel") } },
        )
    }
}

private fun DiaryEntry.toEntity() = DiaryEntryEntity(
    id, date, meal, foodId, name, amount.toPlainString(), basis.csvValue, snapshot,
)

private fun Food.toEntity() = FoodEntity(id, name.trim(), basis.csvValue, archived, nutrients)

@Composable
private fun DiaryScreen(
    date: String,
    entries: List<DiaryEntryEntity>,
    targets: List<TargetEntity>,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (DiaryEntryEntity) -> Unit,
    onDelete: (String) -> Unit,
) {
    val quantities = entries.mapNotNull { entry ->
        runCatching {
            entry.snapshot.forQuantity(entry.amount.toBigDecimal(), Basis.parse(entry.basis))
        }.getOrNull()
    }
    val total = quantities.fold(Nutrients()) { sum, value -> sum + value }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = onPrevious) { Text("‹") }
            Text(date, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 14.dp))
            OutlinedButton(onClick = onNext) { Text("›") }
        }
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("${total.calories.pretty()} kcal", style = MaterialTheme.typography.headlineSmall)
                Text("Protein ${total.protein.pretty()} g · Carbs ${total.carbohydrates.pretty()} g · Fat ${total.fat.pretty()} g")
                Text("Sat fat ${total.saturatedFat.pretty()} g · Sugars ${total.sugars.pretty()} g · Fibre ${total.fiber.pretty()} g")
                Text("Omega 3 ${total.omega3.pretty()} g · Omega 6 ${total.omega6.pretty()} g")
                targets.forEach { target ->
                    val current = total.valueFor(target.nutrient)
                    val progress = targetProgressPercent(current, target.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                    Text("${target.nutrient}: ${current.pretty()} / ${target.amount}")
                    if (progress != null) LinearProgressIndicator(progress = (progress / 100f).coerceIn(0f, 1f), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { Text("Add food") }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            DiaryEntry.meals.forEach { meal ->
                val mealEntries = entries.filter { it.meal == meal }
                val mealCalories = mealEntries.fold(BigDecimal.ZERO) { sum, entry ->
                    sum + entry.snapshot.forQuantity(entry.amount.toBigDecimal(), Basis.parse(entry.basis)).calories
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(meal, style = MaterialTheme.typography.titleLarge)
                        Text("${mealCalories.pretty()} kcal")
                    }
                }
                if (mealEntries.isEmpty()) item { Text("Nothing logged", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(mealEntries, key = { it.id }) { entry ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, style = MaterialTheme.typography.titleMedium)
                                Text("${entry.amount} ${Basis.parse(entry.basis).unit} · ${entry.snapshot.forQuantity(entry.amount.toBigDecimal(), Basis.parse(entry.basis)).calories.pretty()} kcal")
                            }
                            Row {
                                TextButton(onClick = { onEdit(entry) }) { Text("Edit") }
                                TextButton(onClick = { onDelete(entry.id) }) { Text("Delete") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogueScreen(
    foods: List<FoodEntity>,
    recipes: List<app.dailyplate.android.data.RecipeWithIngredients>,
    onAddFood: () -> Unit,
    onAddRecipe: () -> Unit,
    onArchiveFood: (String) -> Unit,
    onEditFood: (String) -> Unit,
) {
    var showingRecipes by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showingRecipes = false }) { Text("Foods") }
            OutlinedButton(onClick = { showingRecipes = true }) { Text("Recipes") }
        }
        if (!showingRecipes) {
            OutlinedTextField(search, { search = it }, label = { Text("Search foods") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = onAddFood, modifier = Modifier.fillMaxWidth()) { Text("Add food") }
            LazyColumn {
                items(foods.filter { it.name.contains(search, ignoreCase = true) }, key = { it.id }) { food ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(food.name, style = MaterialTheme.typography.titleMedium)
                            Text("${food.nutrients.calories.pretty()} kcal / ${if (food.basis == "count") "item" else "100 g"}")
                        }
                        TextButton(onClick = { onEditFood(food.id) }) { Text("Edit") }
                        TextButton(onClick = { onArchiveFood(food.id) }) { Text("Archive") }
                    }
                }
            }
        } else {
            val foodNames = foods.associateBy { it.id }
            Button(onClick = onAddRecipe, modifier = Modifier.fillMaxWidth()) { Text("Create recipe") }
            LazyColumn {
                items(recipes, key = { it.recipe.id }) { recipe ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(recipe.recipe.name, style = MaterialTheme.typography.titleMedium)
                            Text("${recipe.recipe.nutrientsPer100g.calories.pretty()} kcal / 100 g · yield ${recipe.recipe.yieldGrams} g")
                            recipe.ingredients.forEach { ingredient ->
                                val food = foodNames[ingredient.foodId]
                                Text("${food?.name ?: "Saved ingredient"}: ${ingredient.amount} ${food?.let { Basis.parse(it.basis).unit } ?: "g"}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarScreen(dates: List<String>, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Diary history", style = MaterialTheme.typography.titleLarge)
        if (dates.isEmpty()) Text("Days with entries will appear here.")
        LazyColumn { items(dates) { date -> TextButton(onClick = { onSelect(date) }) { Text(date) } } }
    }
}

@Composable
private fun SettingsScreen(
    targets: List<TargetEntity>,
    onSave: (String, String) -> Unit,
    onExportFoods: () -> Unit,
    onExportDiary: () -> Unit,
    onExportRecipes: () -> Unit,
    onImport: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Daily targets", style = MaterialTheme.typography.titleLarge)
        listOf("calories", "fat", "carbohydrates", "protein", "fiber", "sugars").forEach { key ->
            val label = nutrientFields.first { it.first == key }.second
            var amount by remember(targets, key) { mutableStateOf(targets.firstOrNull { it.nutrient == key }?.amount.orEmpty()) }
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it.filter { char -> char.isDigit() || char == '.' } },
                label = { Text("$label target (g or kcal)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                trailingIcon = { TextButton(onClick = { onSave(key, amount) }) { Text("Save") } },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text("Data exchange", style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = onExportFoods, modifier = Modifier.fillMaxWidth()) { Text("Export foods CSV") }
        OutlinedButton(onClick = onExportDiary, modifier = Modifier.fillMaxWidth()) { Text("Export diary CSV") }
        OutlinedButton(onClick = onExportRecipes, modifier = Modifier.fillMaxWidth()) { Text("Export recipes CSV") }
        OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("Import CSV") }
    }
}

@Composable
private fun AddEntryDialog(
    foods: List<FoodEntity>,
    recipes: List<app.dailyplate.android.data.RecipeWithIngredients>,
    date: String,
    onDismiss: () -> Unit,
    onSave: (Food, String, BigDecimal) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Food?>(null) }
    var amount by remember { mutableStateOf("100") }
    var meal by remember { mutableStateOf("Breakfast") }
    var menu by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to $date") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(query, { query = it; selected = null }, label = { Text("Find a food") }, modifier = Modifier.fillMaxWidth())
                foods.filter { it.name.contains(query, true) }.take(5).forEach { row ->
                    TextButton(onClick = { selected = row.toDomain(); query = row.name }, modifier = Modifier.fillMaxWidth()) { Text(row.name) }
                }
                recipes.filter { it.recipe.name.contains(query, true) }.take(5).forEach { recipe ->
                    TextButton(onClick = {
                        selected = Food(recipe.recipe.id, recipe.recipe.name, recipe.recipe.nutrientsPer100g)
                        query = recipe.recipe.name
                    }, modifier = Modifier.fillMaxWidth()) { Text("${recipe.recipe.name} · recipe") }
                }
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount ${selected?.basis?.unit ?: "g"}") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                TextButton(onClick = { menu = true }) { Text(meal) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DiaryEntry.meals.forEach { value -> DropdownMenuItem(text = { Text(value) }, onClick = { meal = value; menu = false }) }
                }
            }
        },
        confirmButton = { TextButton(onClick = {
            val food = selected ?: return@TextButton
            amount.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }?.let { onSave(food.toDomain(), meal, it) }
        }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun EditEntryDialog(entry: DiaryEntryEntity, onDismiss: () -> Unit, onSave: (BigDecimal) -> Unit) {
    var amount by remember(entry.id) { mutableStateOf(entry.amount) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${entry.name}") },
        text = { OutlinedTextField(
            amount,
            { amount = it.filter { char -> char.isDigit() || char == '.' } },
            label = { Text("Amount (${Basis.parse(entry.basis).unit})") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        ) },
        confirmButton = { TextButton(onClick = {
            amount.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }?.let(onSave)
        }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FoodEditorDialog(initial: FoodEntity?, existingFoods: List<FoodEntity>, onDismiss: () -> Unit, onSave: (Food) -> Unit) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var basis by remember(initial?.id) { mutableStateOf(initial?.let { Basis.parse(it.basis) } ?: Basis.GRAMS) }
    var error by remember(initial?.id) { mutableStateOf<String?>(null) }
    val values = remember(initial?.id) {
        val nutrients = initial?.nutrients ?: Nutrients()
        mutableStateListOf(
            nutrients.calories.pretty(), nutrients.fat.pretty(), nutrients.saturatedFat.pretty(),
            nutrients.carbohydrates.pretty(), nutrients.sugars.pretty(), nutrients.protein.pretty(),
            nutrients.fiber.pretty(), nutrients.omega3.pretty(), nutrients.omega6.pretty(),
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New food" else "Edit food") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).height(390.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Food name") }, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row {
                    OutlinedButton(onClick = { basis = Basis.GRAMS }) { Text("Per 100 g${if (basis == Basis.GRAMS) " ✓" else ""}") }
                    OutlinedButton(onClick = { basis = Basis.COUNT }) { Text("Per item${if (basis == Basis.COUNT) " ✓" else ""}") }
                }
                nutrientFields.forEachIndexed { index, field ->
                    OutlinedTextField(values[index], { values[index] = it }, label = { Text(field.second) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = { TextButton(onClick = {
            val numbers = values.map { it.toBigDecimalOrNull() }
            val duplicate = existingFoods.any { it.id != initial?.id && it.name.equals(name.trim(), ignoreCase = true) }
            if (name.isBlank()) error = "Enter a food name."
            else if (duplicate) error = "A food with this name already exists."
            else if (numbers.any { it == null || it.signum() < 0 }) error = "Enter non-negative numbers for all nutrients."
            else onSave(Food(initial?.id ?: UUID.randomUUID().toString(), name, Nutrients(
                calories = numbers[0]!!, fat = numbers[1]!!, saturatedFat = numbers[2]!!, carbohydrates = numbers[3]!!,
                sugars = numbers[4]!!, protein = numbers[5]!!, fiber = numbers[6]!!, omega3 = numbers[7]!!, omega6 = numbers[8]!!,
            ), basis))
        }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RecipeEditorDialog(
    foods: List<FoodEntity>,
    recipes: List<app.dailyplate.android.data.RecipeWithIngredients>,
    onDismiss: () -> Unit,
    onSave: (String, BigDecimal, List<Pair<Food, BigDecimal>>) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var yield by remember { mutableStateOf("100") }
    var error by remember { mutableStateOf<String?>(null) }
    val selectedIds = remember { mutableStateListOf<String>() }
    val amounts = remember { mutableStateListOf<String>() }
    val yieldValue = yield.toBigDecimalOrNull()
    val selectedIngredients = selectedIds.mapIndexedNotNull { index, id ->
        val food = foods.firstOrNull { it.id == id } ?: return@mapIndexedNotNull null
        val amount = amounts.getOrNull(index)?.toBigDecimalOrNull() ?: return@mapIndexedNotNull null
        food.toDomain() to amount
    }
    val preview = if (yieldValue != null && yieldValue.signum() > 0 && selectedIngredients.size == selectedIds.size &&
        selectedIngredients.isNotEmpty() && selectedIngredients.all { it.second.signum() > 0 }) {
        runCatching { calculateRecipe(RecipeDraft(name, yieldValue, selectedIngredients)) }.getOrNull()
    } else null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New recipe") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).height(390.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Recipe name") }, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedTextField(yield, { yield = it }, label = { Text("Final yield in grams") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Text("Choose ingredients and amounts", style = MaterialTheme.typography.titleMedium)
                preview?.let {
                    Text("Calculated per 100 g: ${it.perHundredGrams.calories.pretty()} kcal · Protein ${it.perHundredGrams.protein.pretty()} g · Carbs ${it.perHundredGrams.carbohydrates.pretty()} g · Fat ${it.perHundredGrams.fat.pretty()} g")
                }
                foods.forEach { row ->
                    val index = selectedIds.indexOf(row.id)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Checkbox(checked = index >= 0, onCheckedChange = { checked ->
                            if (checked) { selectedIds += row.id; amounts += "100" }
                            else if (index >= 0) { selectedIds.removeAt(index); amounts.removeAt(index) }
                        })
                        Text(row.name, modifier = Modifier.weight(1f).padding(top = 12.dp))
                        if (index >= 0) OutlinedTextField(amounts[index], { amounts[index] = it }, label = { Text(Basis.parse(row.basis).unit) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = {
            val yieldValue = yield.toBigDecimalOrNull()
            if (name.isBlank()) { error = "Enter a recipe name."; return@TextButton }
            if (recipes.any { it.recipe.name.equals(name.trim(), ignoreCase = true) }) { error = "A recipe with this name already exists."; return@TextButton }
            if (yieldValue == null || yieldValue.signum() <= 0) { error = "Final yield must be greater than zero."; return@TextButton }
            if (amounts.any { it.toBigDecimalOrNull()?.signum()?.let { sign -> sign <= 0 } != false }) {
                error = "Enter a positive amount for every ingredient."
                return@TextButton
            }
            val ingredients = selectedIds.mapIndexedNotNull { index, id ->
                val food = foods.firstOrNull { it.id == id } ?: return@mapIndexedNotNull null
                val amount = amounts[index].toBigDecimalOrNull() ?: return@mapIndexedNotNull null
                food.toDomain() to amount
            }
            if (ingredients.size != selectedIds.size) { error = "Check every ingredient and amount."; return@TextButton }
            runCatching { calculateRecipe(RecipeDraft(name, yieldValue, ingredients)) }
                .onSuccess { onSave(name.trim(), yieldValue, ingredients) }
                .onFailure { error = it.message ?: "The recipe is invalid." }
        }) { Text("Save recipe") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun BigDecimal.pretty() = stripTrailingZeros().toPlainString()
private fun Nutrients.valueFor(key: String) = when (key) {
    "calories" -> calories
    "fat" -> fat
    "saturatedFat" -> saturatedFat
    "carbohydrates" -> carbohydrates
    "protein" -> protein
    "fiber" -> fiber
    "sugars" -> sugars
    "omega3" -> omega3
    "omega6" -> omega6
    else -> BigDecimal.ZERO
}
