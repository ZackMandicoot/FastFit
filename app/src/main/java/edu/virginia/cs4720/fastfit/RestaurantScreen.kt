package edu.virginia.cs4720.fastfit

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import android.media.MediaRecorder
import android.media.MediaPlayer
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.CameraController
import androidx.camera.view.PreviewView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import java.io.File
import coil.compose.AsyncImage
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.google.firebase.firestore.Query
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.TextButton
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.CircularProgressIndicator
import coil.compose.SubcomposeAsyncImage
import com.google.firebase.firestore.Blob
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

// UVA-inspired palette matching the mockup
private val FastFitNavy = Color(0xFF13294B)
private val FastFitOrange = Color(0xFFE57200)
private val FastFitGreen = Color(0xFF4CAF50)
private val LightPageBg = Color(0xFFF5F6F8)

data class RestaurantItem(
    val id: String,
    val name: String,
    val badgeText: String,
    val badgeColor: Color,
    val imageUrl: String = ""
)

// Default placeholder data — add the rest of your restaurants here once collected
val defaultRestaurants = listOf(
    RestaurantItem(
        id = "default_1",
        name = "DEFAULT\nRESTAURANT",
        badgeText = "FF",
        badgeColor = FastFitOrange
    )
)

@Composable
fun RestaurantScreen(
    restaurants: List<RestaurantItem> = defaultRestaurants,
    onBackClick: () -> Unit = {},
    onRestaurantClick: (RestaurantItem) -> Unit = {},
    onReviewClick: () -> Unit = {},
    onHomeClick: () -> Unit = {},
    onFoodLogClick: () -> Unit = {}
) {
    val db = remember { FirebaseFirestore.getInstance() }

    var firebaseRestaurants by remember {
        mutableStateOf(emptyList<RestaurantItem>())
    }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val listener = db.collection("restaurants")
            .addSnapshotListener { snapshot, error ->

                if (error != null) {
                    errorMessage = "Unable to load restaurants: ${error.message}"
                    isLoading = false
                } else {
                    firebaseRestaurants = snapshot?.documents?.map { document ->

                        val name = document.getString("name")
                            ?: document.id

                        RestaurantItem(
                            id = document.id,
                            name = name,
                            badgeText = name.take(2).uppercase(),
                            badgeColor = FastFitOrange,
                            imageUrl = document.getString("imageUrl") ?: ""
                        )
                    } ?: emptyList()

                    errorMessage = ""
                    isLoading = false
                }
            }

        onDispose {
            listener.remove()
        }
    }

    var searchQuery by remember { mutableStateOf("") }

    var showReviewDialog by rememberSaveable {
        mutableStateOf(false)
    }

    val filteredRestaurants = remember(searchQuery, firebaseRestaurants) {
        if (searchQuery.isBlank()) {
            firebaseRestaurants
        } else {
            firebaseRestaurants.filter {
                it.name.replace("\n", " ")
                    .contains(searchQuery.trim(), ignoreCase = true)
            }
        }
    }

    if (showReviewDialog) {
        ReviewDialog(
            restaurants = filteredRestaurants,
            onDismiss = { showReviewDialog = false }
        )
    }

    Scaffold(
        topBar = {
            RestaurantTopBar(onBackClick = onBackClick)
        },
        bottomBar = {
            RestaurantBottomBar(
                onHomeClick = onHomeClick,
                onFoodLogClick = onFoodLogClick
            )
        },
        containerColor = LightPageBg
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search restaurants",
                            tint = Color.DarkGray
                        )
                    },
                    placeholder = {
                        Text(
                            text = "SEARCH FOR A RESTAURANT",
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = FastFitNavy,
                        unfocusedBorderColor = Color(0xFF4A4A4A)
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (isLoading) {
                    CircularProgressIndicator()
                }

                if (errorMessage.isNotEmpty()) {
                    Text(errorMessage, color = Color.Red)
                }

                // 3-Column Restaurant Grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredRestaurants, key = { it.id }) { restaurant ->
                        RestaurantCard(
                            restaurant = restaurant,
                            onClick = { onRestaurantClick(restaurant) }
                        )
                    }
                }
            }

            // Bottom-right Review Action Button matching mockup
            ReviewFloatingButton(
                onClick = { showReviewDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 10.dp)
            )
        }
    }
}

@Composable
private fun RestaurantTopBar(onBackClick: () -> Unit) {
    Surface(
        color = FastFitNavy,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Surface(
                color = FastFitOrange,
                shape = RoundedCornerShape(8.dp),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clickable(onClick = onBackClick)
            ) {
                Text(
                    text = "Log out",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Text(
                text = "FAST FIT\nRESTAURANTS",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
private fun RestaurantCard(
    restaurant: RestaurantItem,
    onClick: () -> Unit
) {
    val logoRes = when (restaurant.id) {
        "chickfila" -> R.drawable.chickfila
        "chipotle" -> R.drawable.chipotle
        "subway" -> R.drawable.subway
        "taco_bell" -> R.drawable.taco_bell
        "wendys" -> R.drawable.wendys
        else -> null
    }
    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.2.dp, Color(0xFF333333)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.78f)
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            Text(
                text = restaurant.name.uppercase(),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF1A1A1A),
                textAlign = TextAlign.Center,
                lineHeight = 14.sp,
                maxLines = 2
            )

            if (logoRes != null) {
                Image(
                    painter = painterResource(id = logoRes),
                    contentDescription = restaurant.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(72.dp)
                )
            } else {
                Text(
                    text = restaurant.badgeText,
                    color = FastFitOrange,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        }
    }
}

@Composable
private fun ReviewFloatingButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Surface(
            color = FastFitOrange,
            shape = RoundedCornerShape(8.dp),
            shadowElevation = 4.dp,
            modifier = Modifier.padding(top = 18.dp)
        ) {
            Text(
                text = "REVIEW",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        Surface(
            color = FastFitGreen,
            shape = CircleShape,
            shadowElevation = 4.dp,
            modifier = Modifier
                .size(34.dp)
                .offset(y = 0.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add review",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun RestaurantBottomBar(
    onHomeClick: () -> Unit,
    onFoodLogClick: () -> Unit
) {
    Surface(
        color = FastFitNavy,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable(onClick = onHomeClick)
            ) {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = "Home",
                    tint = FastFitOrange,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "HOME",
                    color = FastFitOrange,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable(onClick = onFoodLogClick)
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "Food Log / Favorites",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "FOOD LOG",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ReviewDialog(
    restaurants: List<RestaurantItem>,
    onDismiss: () -> Unit
) {
    var selectedId by rememberSaveable {
        mutableStateOf("")
    }

    var comment by rememberSaveable {
        mutableStateOf("")
    }

    var rating by rememberSaveable {
        mutableStateOf(0)
    }

    var expanded by remember {
        mutableStateOf(false)
    }

    var isSubmitting by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var reviews by remember(selectedId) {
        mutableStateOf<List<CommunityReview>>(emptyList())
    }

    var reviewLoadError by remember(selectedId) {
        mutableStateOf("")
    }

    val selectedRestaurant = restaurants.find {
        it.id == selectedId
    }

    DisposableEffect(selectedId) {
        val listener = if (selectedId.isNotBlank()) {
            FirebaseFirestore.getInstance()
                .collection("restaurants")
                .document(selectedId)
                .collection("reviews")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        reviewLoadError = "Unable to load reviews."
                    } else {
                        reviewLoadError = ""
                        reviews = snapshot?.documents?.map { doc ->
                            CommunityReview(
                                id = doc.id,
                                rating = doc.getLong("rating") ?: 0,
                                comment = doc.getString("comment") ?: "",
                                photoData = doc.getBlob("photoData")?.toBytes(),
                                audioData = doc.getBlob("audioData")?.toBytes()
                            )
                        } ?: emptyList()
                    }
                }
        } else {
            null
        }

        onDispose {
            listener?.remove()
        }
    }

    val context = LocalContext.current

    var showCamera by rememberSaveable {
        mutableStateOf(false)
    }

    var photoPath by rememberSaveable {
        mutableStateOf("")
    }

    var audioPath by rememberSaveable {
        mutableStateOf("")
    }

    var recorder by remember {
        mutableStateOf<MediaRecorder?>(null)
    }

    var player by remember {
        mutableStateOf<MediaPlayer?>(null)
    }

    var isRecording by remember {
        mutableStateOf(false)
    }

    var isPlaying by remember {
        mutableStateOf(false)
    }

    fun startRecording() {
        if (isRecording || isPlaying) return

        val file = File(
            context.cacheDir,
            "review_${System.currentTimeMillis()}.m4a"
        )

        var newRecorder: MediaRecorder? = null

        try {
            newRecorder = if (Build.VERSION.SDK_INT >= 31) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }

            newRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }

            if (audioPath.isNotEmpty()) {
                File(audioPath).delete()
            }

            recorder = newRecorder
            audioPath = file.absolutePath
            isRecording = true
            errorMessage = ""

        } catch (e: Exception) {
            newRecorder?.release()
            file.delete()
            errorMessage = "Unable to start recording."
        }
    }

    fun stopRecording() {
        try {
            recorder?.stop()
        } catch (e: Exception) {
            File(audioPath).delete()
            audioPath = ""
            errorMessage = "Recording was too short or failed."
        } finally {
            recorder?.release()
            recorder = null
            isRecording = false
        }
    }

    val microphonePermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                startRecording()
            } else {
                errorMessage = "Microphone permission denied."
            }
        }

    val cameraPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                showCamera = true
            } else {
                errorMessage = "Camera permission denied."
            }
        }

    if (showCamera) {
        ReviewCamera(
            onPhotoTaken = { path ->
                photoPath = path
                showCamera = false
            },
            onDismiss = {
                showCamera = false
            }
        )
    }

    val audioLifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(audioLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                if (isRecording) {
                    stopRecording()
                }

                player?.release()
                player = null
                isPlaying = false
            }
        }

        audioLifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            audioLifecycleOwner.lifecycle.removeObserver(observer)

            if (isRecording) {
                stopRecording()
            }

            player?.release()
            player = null
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!isSubmitting) onDismiss()
        },
        title = {
            Text("Write a Review")
        },
        text = {
            Column {
                Box {
                    TextButton(
                        onClick = { expanded = true },
                        enabled = !isSubmitting
                    ) {
                        Text(
                            selectedRestaurant?.name
                                ?.replace("\n", " ")
                                ?: "Select Restaurant"
                        )
                    }

                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = {
                            expanded = false
                        }
                    ) {
                        restaurants.forEach { restaurant ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        restaurant.name
                                            .replace("\n", " ")
                                    )
                                },
                                onClick = {
                                    selectedId = restaurant.id
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                Text("Rating")

                Row {
                    (1..5).forEach { star ->
                        Text(
                            text = if (star <= rating) "★" else "☆",
                            fontSize = 30.sp,
                            color = FastFitOrange,
                            modifier = Modifier
                                .clickable(enabled = !isSubmitting) {
                                    rating = star
                                }
                                .padding(4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = comment,
                    onValueChange = {
                        if (it.length <= 2000) comment = it
                    },
                    label = { Text("Write your review") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    enabled = !isSubmitting
                )

                TextButton(
                    enabled = !isSubmitting && !isRecording && !isPlaying,
                    onClick = {
                        if (
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            showCamera = true
                        } else {
                            cameraPermissionLauncher.launch(
                                Manifest.permission.CAMERA
                            )
                        }
                    }
                ) {
                    Text("TAKE PHOTO")
                }

                if (photoPath.isNotEmpty()) {
                    AsyncImage(
                        model = File(photoPath),
                        contentDescription = "Review photo",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                    )
                }

                TextButton(
                    enabled = !isSubmitting && !isPlaying,
                    onClick = {
                        if (isRecording) {
                            stopRecording()
                        } else {
                            if (
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                            ) {
                                startRecording()
                            } else {
                                microphonePermissionLauncher.launch(
                                    Manifest.permission.RECORD_AUDIO
                                )
                            }
                        }
                    }
                ) {
                    Text(
                        text = if (isRecording)
                            "STOP RECORDING"
                        else
                            "RECORD AUDIO",
                        color = if (isRecording)
                            Color.Red
                        else
                            FastFitNavy
                    )
                }

                if (audioPath.isNotEmpty() && !isRecording) {
                    Row {
                        TextButton(
                            enabled = !isPlaying && !isSubmitting,
                            onClick = {
                                try {
                                    player = MediaPlayer().apply {
                                        setDataSource(audioPath)
                                        prepare()

                                        setOnCompletionListener {
                                            it.release()
                                            player = null
                                            isPlaying = false
                                        }

                                        start()
                                    }

                                    isPlaying = true

                                } catch (e: Exception) {
                                    player?.release()
                                    player = null
                                    isPlaying = false
                                    errorMessage = "Unable to play recording."
                                }
                            }
                        ) {
                            Text(
                                if (isPlaying) "PLAYING..."
                                else "PLAY AUDIO"
                            )
                        }

                        TextButton(
                            enabled = !isPlaying && !isSubmitting,
                            onClick = {
                                File(audioPath).delete()
                                audioPath = ""
                            }
                        ) {
                            Text("DELETE")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Community Reviews",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )

                if (reviewLoadError.isNotEmpty()) {
                    Text(reviewLoadError, color = Color.Red)
                } else if (reviews.isEmpty()) {
                    Text("No reviews available.")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    ) {
                        items(reviews, key = { it.id }) { review ->
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = "${review.rating}/5 ★",
                                    fontWeight = FontWeight.Bold,
                                    color = FastFitOrange
                                )

                                Text(
                                    text = review.comment,
                                    fontSize = 13.sp
                                )

                                if (review.photoData != null) {
                                    AsyncImage(
                                        model = review.photoData,
                                        contentDescription = "Review photo",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp)
                                    )
                                }

                                if (review.audioData != null) {
                                    TextButton(
                                        enabled = !isRecording &&
                                                !isPlaying &&
                                                !isSubmitting,
                                        onClick = {
                                            var newPlayer: MediaPlayer? = null
                                            var audioFile: File? = null

                                            try {
                                                val file = File.createTempFile(
                                                    "community_review_",
                                                    ".m4a",
                                                    context.cacheDir
                                                )

                                                audioFile = file
                                                file.writeBytes(review.audioData)

                                                newPlayer = MediaPlayer()
                                                newPlayer.setDataSource(file.absolutePath)
                                                newPlayer.prepare()

                                                newPlayer.setOnCompletionListener {
                                                    it.release()
                                                    player = null
                                                    isPlaying = false
                                                    file.delete()
                                                }

                                                player = newPlayer
                                                newPlayer.start()
                                                isPlaying = true

                                            } catch (e: Exception) {
                                                newPlayer?.release()
                                                audioFile?.delete()
                                                player = null
                                                isPlaying = false
                                                errorMessage = "Unable to play review audio."
                                            }
                                        }
                                    ) {
                                        Text("PLAY AUDIO")
                                    }
                                }
                            }
                        }
                    }
                }

                if (errorMessage.isNotEmpty()) {
                    Text(
                        text = errorMessage,
                        color = Color.Red
                    )
                }
            }
        },

        confirmButton = {
            TextButton(
                enabled = selectedRestaurant != null &&
                        rating > 0 &&
                        comment.isNotBlank() &&
                        !isSubmitting && !isRecording && !isPlaying,
                onClick = {
                    val userId = FirebaseAuth.getInstance()
                        .currentUser?.uid

                    if (userId == null) {
                        errorMessage = "Please log in."
                    } else {
                        isSubmitting = true
                        errorMessage = ""

                        val review = hashMapOf<String, Any>(
                            "userId" to userId,
                            "rating" to rating,
                            "comment" to comment.trim(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "photoUrl" to "",
                            "audioUrl" to ""
                        )

                        try {
                            if (photoPath.isNotEmpty()) {
                                val photoBytes = compressReviewPhoto(photoPath)

                                require(photoBytes.size <= 250_000) {
                                    "Photo is too large."
                                }

                                review["photoData"] = Blob.fromBytes(photoBytes)
                            }

                            if (audioPath.isNotEmpty()) {
                                val audioFile = File(audioPath)

                                require(audioFile.length() <= 500_000) {
                                    "Audio is too long. Record a shorter clip."
                                }

                                review["audioData"] =
                                    Blob.fromBytes(audioFile.readBytes())
                            }
                        } catch (e: Exception) {
                            isSubmitting = false
                            errorMessage = e.message ?: "Unable to attach media."
                            return@TextButton
                        }

                        FirebaseFirestore.getInstance()
                            .collection("restaurants")
                            .document(selectedId)
                            .collection("reviews")
                            .add(review)
                            .addOnSuccessListener {
                                isSubmitting = false
                                onDismiss()
                            }
                            .addOnFailureListener {
                                isSubmitting = false
                                errorMessage =
                                    it.message ?: "Unable to submit review."
                            }
                    }
                }
            ) {
                Text(
                    if (isSubmitting) "Submitting..."
                    else "Submit"
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ReviewCamera(
    onPhotoTaken: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var error by remember { mutableStateOf("") }
    var capturing by remember { mutableStateOf(false) }

    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
        }
    }

    DisposableEffect(controller, lifecycleOwner) {
        controller.bindToLifecycle(lifecycleOwner)

        onDispose {
            controller.unbind()
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!capturing) onDismiss()
        },
        title = { Text("Take a Photo") },
        text = {
            Column {
                AndroidView(
                    factory = {
                        PreviewView(it).apply {
                            implementationMode =
                                PreviewView.ImplementationMode.COMPATIBLE
                            this.controller = controller
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                )

                if (error.isNotEmpty()) {
                    Text(error, color = Color.Red)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !capturing,
                onClick = {
                    capturing = true

                    val file = File(
                        context.cacheDir,
                        "review_${System.currentTimeMillis()}.jpg"
                    )

                    controller.takePicture(
                        ImageCapture.OutputFileOptions
                            .Builder(file)
                            .build(),
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(
                                output: ImageCapture.OutputFileResults
                            ) {
                                onPhotoTaken(file.absolutePath)
                            }

                            override fun onError(
                                exception: ImageCaptureException
                            ) {
                                capturing = false
                                error = "Unable to take photo."
                                file.delete()
                            }
                        }
                    )
                }
            ) {
                Text(if (capturing) "Capturing..." else "Capture")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !capturing
            ) {
                Text("Cancel")
            }
        }
    )
}

private fun compressReviewPhoto(path: String): ByteArray {
    val bitmap = BitmapFactory.decodeFile(path)
        ?: throw IllegalArgumentException("Invalid photo")

    val scale = minOf(
        1f,
        480f / maxOf(bitmap.width, bitmap.height)
    )

    val resized = Bitmap.createScaledBitmap(
        bitmap,
        (bitmap.width * scale).toInt().coerceAtLeast(1),
        (bitmap.height * scale).toInt().coerceAtLeast(1),
        true
    )

    val output = ByteArrayOutputStream()

    resized.compress(
        Bitmap.CompressFormat.JPEG,
        65,
        output
    )

    return output.toByteArray()
}

data class CommunityReview(
    val id: String,
    val rating: Long,
    val comment: String,
    val photoData: ByteArray? = null,
    val audioData: ByteArray? = null
)

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun RestaurantScreenPreview() {
    RestaurantScreen()
}