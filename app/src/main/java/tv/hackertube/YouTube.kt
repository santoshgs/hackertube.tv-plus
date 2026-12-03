package tv.hackertube

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri

enum class VideoPlayer(
    val label: String,
    val packages: List<String?>,
    val missingMessage: String,
) {
    YouTube(
        label = "YouTube",
        packages = listOf(
            "com.google.android.youtube.tv", // Android TV and Google TV
            "com.amazon.firetv.youtube", // Fire TV
            null, // anything else that opens YouTube links
        ),
        missingMessage = "Install YouTube to play videos",
    ),
    SmartTube(
        label = "SmartTube",
        packages = listOf(
            "com.liskovsoft.smartyoutubetv2", // SmartTube stable
            "com.liskovsoft.smarttubetv.beta", // SmartTube beta
            "com.liskovsoft.smarttubetv", // SmartTube legacy
            "app.smarttube.fdroid", // SmartTube F-Droid
        ),
        missingMessage = "Install SmartTube to play videos",
    ),
}

/** Plays [vid] in the selected [player] app on the TV. */
fun Context.playVideo(vid: String, player: VideoPlayer = VideoPlayer.YouTube) {
    val link = "https://www.youtube.com/watch?v=$vid".toUri()
    for (app in player.packages) {
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, link).setPackage(app)
                    // YouTube for TV then opens its bare player, and Back comes straight back here
                    // instead of to YouTube's home screen.
                    .putExtra("force_fullscreen", true)
                    .putExtra("finish_on_ended", true),
            )
            return
        } catch (_: ActivityNotFoundException) {
        }
    }
    Toast.makeText(this, player.missingMessage, Toast.LENGTH_LONG).show()
}
