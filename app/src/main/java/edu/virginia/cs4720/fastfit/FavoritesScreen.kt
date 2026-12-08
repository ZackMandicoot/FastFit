package edu.virginia.cs4720.fastfit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import android.content.ClipData
import android.widget.Toast
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

private val FavNavy = Color(0xFF13294B)
private val FavOrange = Color(0xFFE57200)
private val FavGreen = Color(0xFF4CAF50)
private val FavBg = Color(0xFFF5F6F8)

data class FavoriteMeal(
    val id: String,
    val restaurantName: String,
    val mealName: String,
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatGrams: Int,
    val mealId: String = ""
)

fun MenuItem.toFavoriteMeal(
    restaurantName: String = "Default Restaurant"
): FavoriteMeal =
    FavoriteMeal(
        id = "${restaurantId}_${id}",
        restaurantName = restaurantName.replace("\n", " "),
        mealName = name,
        calories = calories,
        proteinGrams = proteinGrams,
        carbsGrams = carbsGrams,
        fatGrams = fatGrams,
        mealId = id
    )

val defaultFavoriteMeals = listOf(
    FavoriteMeal(
        id = "fav_default_1",
        restaurantName = "Default Restaurant",
        mealName = "Default Grilled Chicken Bowl",
        calories = 410,
        proteinGrams = 42,
        carbsGrams = 22,
        fatGrams = 14
    )
)

private const val FAVORITES_PREFS_NAME = "fastfit_user_favorites"

fun loadUserFavorites(context: Context, userId: String?): List<FavoriteMeal> {
    if (userId.isNullOrBlank()) return emptyList()
    val prefs = context.getSharedPreferences(FAVORITES_PREFS_NAME, Context.MODE_PRIVATE)
    val rawJson = prefs.getString("favorites_$userId", null) ?: return emptyList()

    return try {
        val jsonArray = JSONArray(rawJson)
        List(jsonArray.length()) { index ->
            val obj = jsonArray.getJSONObject(index)
            FavoriteMeal(
                id = obj.getString("id"),
                restaurantName = obj.getString("restaurantName"),
                mealName = obj.getString("mealName"),
                calories = obj.getInt("calories"),
                proteinGrams = obj.getInt("proteinGrams"),
                carbsGrams = obj.getInt("carbsGrams"),
                fatGrams = obj.getInt("fatGrams"),
                mealId = obj.optString("mealId", "")
            )
        }
    } catch (e: Exception) {
        emptyList()
    }
}

fun saveUserFavorites(context: Context, userId: String?, meals: List<FavoriteMeal>) {
    if (userId.isNullOrBlank()) return
    val jsonArray = JSONArray()
    meals.forEach { meal ->
        val obj = JSONObject().apply {
            put("id", meal.id)
            put("mealId", meal.mealId)
            put("restaurantName", meal.restaurantName)
            put("mealName", meal.mealName)
            put("calories", meal.calories)
            put("proteinGrams", meal.proteinGrams)
            put("carbsGrams", meal.carbsGrams)
            put("fatGrams", meal.fatGrams)
        }
        jsonArray.put(obj)
    }
    context.getSharedPreferences(FAVORITES_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString("favorites_$userId", jsonArray.toString())
        .apply()
}

@Composable
fun FavoritesScreen(
    favoriteMeals: List<FavoriteMeal> = defaultFavoriteMeals,
    onRemoveFavorite: (FavoriteMeal) -> Unit = {},
    onClearFavorites: () -> Unit = {},
    onAddMoreClick: () -> Unit = {},
    onHomeClick: () -> Unit = {},
    onFoodLogClick: () -> Unit = {}
) {
    val context = LocalContext.current
    var mapMeal by remember { mutableStateOf<FavoriteMeal?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FavBg)
    ) {
        // Top Navy Header
        Surface(
            color = FavNavy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "FAVORITES",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        // Scrollable Favorites List
        if (favoriteMeals.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "No favorites yet. Tap ADD MORE or ADD TO LOG on a menu item!",
                    fontSize = 14.sp,
                    color = Color.DarkGray,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(favoriteMeals, key = { it.id }) { meal ->
                    FavoriteMealCard(
                        meal = meal,
                        onHeartClick = { onRemoveFavorite(meal) },
                        onMapClick = { mapMeal = meal }
                    )
                }
            }
        }

        // Action Bar: CLEAR FAVORITES | SHARE | ADD MORE
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Button(
                onClick = onClearFavorites,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FavNavy),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text(
                    text = "CLEAR\nFAVORITES",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = 12.sp
                )
            }

            Button(
                onClick = {
                    if (favoriteMeals.isEmpty()) {
                        Toast.makeText(
                            context,
                            "Add some meals first!",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        runCatching {
                            shareFavoritesImage(context, favoriteMeals)
                        }.onFailure {
                            Toast.makeText(
                                context,
                                "Unable to share favorites.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FavNavy),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "SHARE",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 12.sp
                    )
                }
            }

            Button(
                onClick = onAddMoreClick,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FavOrange),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text(
                    text = "ADD\nMORE",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = 12.sp
                )
            }
        }

        // Bottom Navigation Bar: HOME | FOOD LOG
        Surface(
            color = FavNavy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(vertical = 8.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onHomeClick)
                        .padding(vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = "Home",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "HOME",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onFoodLogClick)
                        .padding(vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Food Log",
                        tint = FavOrange,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "FOOD LOG",
                        color = FavOrange,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    mapMeal?.let { selected ->
        val context = LocalContext.current
        val restaurantName = selected.restaurantName.lowercase()
        val restaurantPoint = when {
            "chick-fil-a" in restaurantName || "chick fil a" in restaurantName ->
                GeoPoint(38.035801, -78.506721)
            "chipotle" in restaurantName ->
                GeoPoint(38.034982, -78.500307)
            "subway" in restaurantName ->
                GeoPoint(38.035801, -78.506721)
            "taco bell" in restaurantName ->
                GeoPoint(38.047298, -78.504578)
            "wendy" in restaurantName ->
                GeoPoint(38.033892, -78.4865)
            else ->
                GeoPoint(38.0336, -78.484878)
        }

        AlertDialog(
            onDismissRequest = { mapMeal = null },
            shape = RoundedCornerShape(28.dp),
            title = {
                Column {
                    Text(
                        text = selected.restaurantName,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = FavNavy
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = selected.mealName,
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            Configuration.getInstance().userAgentValue = ctx.packageName
                            MapView(ctx).apply {
                                setTileSource(TileSourceFactory.MAPNIK)
                                setMultiTouchControls(true)
                                controller.setZoom(15.5)
                                controller.setCenter(restaurantPoint)

                                val pin = Marker(this).apply {
                                    position = restaurantPoint
                                    title = "${selected.restaurantName} (${selected.mealName})"
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                }
                                overlays.add(pin)
                            }
                        },
                        update = { mapView ->
                            mapView.overlays.removeAll { it is Marker }
                            val updatedPin = Marker(mapView).apply {
                                position = restaurantPoint
                                title = "${selected.restaurantName} (${selected.mealName})"
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            }
                            mapView.overlays.add(updatedPin)
                            mapView.controller.setCenter(restaurantPoint)
                            mapView.invalidate()
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            },
            confirmButton = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            val query = Uri.encode("${selected.restaurantName} Charlottesville VA")
                            val mapIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("geo:0,0?q=$query")
                            )
                            runCatching { context.startActivity(mapIntent) }
                        }
                    ) {
                        Text(
                            text = "Go to Google Maps",
                            color = FavOrange,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(onClick = { mapMeal = null }) {
                        Text(
                            text = "Close",
                            color = FavNavy,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun FavoriteMealCard(
    meal: FavoriteMeal,
    onHeartClick: () -> Unit,
    onMapClick: () -> Unit
) {
    val context = LocalContext.current

    val imageName = if (meal.mealId.firstOrNull()?.isDigit() == true) {
        "meal_${meal.mealId}"
    } else {
        meal.mealId
    }

    val imageRes = remember(imageName, context) {
        context.resources.getIdentifier(
            imageName,
            "drawable",
            context.packageName
        )
    }

    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFCCCCCC)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFEAF0E6))
            ) {
                if (imageRes != 0) {
                    Image(
                        painter = painterResource(id = imageRes),
                        contentDescription = meal.mealName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Restaurant,
                        contentDescription = meal.mealName,
                        tint = Color(0xFF3E7B48),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = meal.mealName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1A1A)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "CALORIES: ${meal.calories}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FavGreen
                )
                Text(
                    text = "PROTEIN: ${meal.proteinGrams}g",
                    fontSize = 12.sp,
                    color = Color(0xFF222222)
                )
                Text(
                    text = "CARBS: ${meal.carbsGrams}g   FAT: ${meal.fatGrams}g",
                    fontSize = 12.sp,
                    color = Color(0xFF222222)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onHeartClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Remove from favorites",
                        tint = FavGreen,
                        modifier = Modifier.size(26.dp)
                    )
                }

                IconButton(
                    onClick = onMapClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Find restaurant on map",
                        tint = FavGreen,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

private fun shareFavoritesImage(
    context: Context,
    meals: List<FavoriteMeal>
) {
    val width = 1080
    val height = 220 + maxOf(meals.size, 1) * 220

    val bitmap = Bitmap.createBitmap(
        width,
        height,
        Bitmap.Config.ARGB_8888
    )

    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    canvas.drawColor(android.graphics.Color.WHITE)

    paint.color = android.graphics.Color.parseColor("#13294B")
    canvas.drawRect(0f, 0f, 1080f, 150f, paint)

    paint.color = android.graphics.Color.WHITE
    paint.textSize = 52f
    paint.typeface = Typeface.DEFAULT_BOLD

    canvas.drawText("FASTFIT FAVORITES", 40f, 95f, paint)

    var y = 220f

    meals.forEach { meal ->
        paint.color = android.graphics.Color.parseColor("#13294B")
        paint.textSize = 34f
        paint.typeface = Typeface.DEFAULT_BOLD

        canvas.drawText(
            meal.mealName.take(45),
            40f,
            y,
            paint
        )

        paint.textSize = 28f
        paint.typeface = Typeface.DEFAULT

        canvas.drawText(
            meal.restaurantName,
            40f,
            y + 42f,
            paint
        )

        paint.color = android.graphics.Color.parseColor("#3E7B48")

        canvas.drawText(
            "Calories: ${meal.calories} | Protein: ${meal.proteinGrams}g",
            40f,
            y + 84f,
            paint
        )

        canvas.drawText(
            "Carbs: ${meal.carbsGrams}g | Fat: ${meal.fatGrams}g",
            40f,
            y + 126f,
            paint
        )

        paint.color = android.graphics.Color.LTGRAY

        canvas.drawRect(
            40f,
            y + 160f,
            1040f,
            y + 163f,
            paint
        )

        y += 220f
    }

    val folder = File(context.cacheDir, "shared")
    folder.mkdirs()

    val file = File(
        folder,
        "fastfit_${System.currentTimeMillis()}.png"
    )

    file.outputStream().use {
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
    }

    bitmap.recycle()

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("FastFit Favorites", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    context.startActivity(
        Intent.createChooser(
            shareIntent,
            "Share FastFit Favorites"
        )
    )
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun FavoritesScreenPreview() {
    FavoritesScreen()
}