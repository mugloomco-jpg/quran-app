# Keep Media3 session classes referenced from the manifest.
-keep class androidx.media3.session.** { *; }

# The app's own model and entity classes are read reflectively by Room and Gson-free
# code paths, so keep their names and members.
-keep class com.ahmed.quran.domain.model.** { *; }
-keep class com.ahmed.quran.data.local.entity.** { *; }
# The media session service is started by name from the manifest.
-keep class com.ahmed.quran.data.audio.QuranPlaybackService { *; }
