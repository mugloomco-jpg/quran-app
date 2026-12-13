package com.ahmed.quran.presentation.qibla

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ahmed.quran.core.ArabicText
import com.ahmed.quran.di.LocalServiceLocator
import com.ahmed.quran.presentation.components.LoadingState
import com.ahmed.quran.presentation.theme.Gold
import com.ahmed.quran.presentation.theme.TealDeep
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QiblaScreen(onBack: () -> Unit) {
    val locator = LocalServiceLocator.current
    val viewModel: QiblaViewModel = viewModel(
        factory = viewModelFactory {
            initializer { QiblaViewModel(locator.prayerRepository) }
        }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val hasRotationVector = remember {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
    }
    val hasMagnetometer = remember {
        sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null &&
            sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
    }
    val sensorAvailable = hasRotationVector || hasMagnetometer

    var azimuth by remember { mutableFloatStateOf(Float.NaN) }

    DisposableEffect(sensorManager, sensorAvailable) {
        if (sensorManager == null || !sensorAvailable) return@DisposableEffect onDispose { }
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        val rotation = FloatArray(9)
        val orientation = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> event.values.copyInto(gravity)
                    Sensor.TYPE_MAGNETIC_FIELD -> event.values.copyInto(geomagnetic)
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotation, event.values)
                        SensorManager.getOrientation(rotation, orientation)
                        azimuth = normalizeDegrees(Math.toDegrees(orientation[0].toDouble()).toFloat())
                        return
                    }
                }
                if (SensorManager.getRotationMatrix(rotation, null, gravity, geomagnetic)) {
                    SensorManager.getOrientation(rotation, orientation)
                    azimuth = normalizeDegrees(Math.toDegrees(orientation[0].toDouble()).toFloat())
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (hasRotationVector) {
            sensorManager.registerListener(
                listener,
                sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR),
                SensorManager.SENSOR_DELAY_UI
            )
        } else {
            sensorManager.registerListener(
                listener,
                sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                SensorManager.SENSOR_DELAY_UI
            )
            sensorManager.registerListener(
                listener,
                sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD),
                SensorManager.SENSOR_DELAY_UI
            )
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                title = { Text("القبلة") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        if (state.loading) {
            LoadingState(Modifier.padding(padding))
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (!sensorAvailable) {
                Text(
                    text = "الجهاز لا يحتوي على مغناطيسية (بوصلة). لا يمكن تحديد الاتجاه، " +
                        "لكن اتجاه القبلة من موقعك هو ${ArabicText.toArabicDigits(state.bearing.toInt())} درجة من الشمال.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
                return@Column
            }

            val needle = if (azimuth.isNaN()) state.bearing else normalizeDegrees(state.bearing - azimuth)
            val animated by animateFloatAsState(targetValue = needle, label = "qibla-needle")

            Box(modifier = Modifier.size(300.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(color = TealDeep.copy(alpha = 0.12f), radius = radius)
                    drawCircle(color = TealDeep, radius = radius, style = Stroke(width = 6f))
                    for (i in 0 until 24) {
                        val angle = Math.toRadians(i * 15.0)
                        val outer = radius - 8f
                        val inner = if (i % 6 == 0) radius - 40f else radius - 22f
                        drawLine(
                            color = TealDeep.copy(alpha = if (i % 6 == 0) 1f else 0.35f),
                            start = Offset(
                                center.x + (inner * sin(angle)).toFloat(),
                                center.y - (inner * cos(angle)).toFloat()
                            ),
                            end = Offset(
                                center.x + (outer * sin(angle)).toFloat(),
                                center.y - (outer * cos(angle)).toFloat()
                            ),
                            strokeWidth = if (i % 6 == 0) 6f else 3f
                        )
                    }
                    rotate(degrees = animated, pivot = center) {
                        val tip = Offset(center.x, center.y - radius + 44f)
                        val left = Offset(center.x - 34f, center.y + 60f)
                        val right = Offset(center.x + 34f, center.y + 60f)
                        val path = Path().apply {
                            moveTo(tip.x, tip.y)
                            lineTo(left.x, left.y)
                            lineTo(right.x, right.y)
                            close()
                        }
                        drawPath(path, color = Gold)
                        drawLine(color = Gold, start = center, end = Offset(center.x, center.y + 60f), strokeWidth = 8f)
                    }
                    drawCircle(color = TealDeep, radius = 12f, center = center)
                }
            }

            Text(
                text = "الكعبة على ${ArabicText.toArabicDigits(state.bearing.toInt())}° من الشمال",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 24.dp)
            )
            Text(
                text = if (azimuth.isNaN()) "جاري قراءة البوصلة..." else "الهاتف متجه إلى ${ArabicText.toArabicDigits(azimuth.toInt())}°",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                text = "الموقع: ${state.locationLabel}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                textAlign = TextAlign.Center
            )
            Text(
                text = "أمسك الهاتف أفقياً وأبعده عن المعادن. الاتجاه يُحسب من مغناطيسية الجهاز وموقعك، وليس من الشبكة.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun normalizeDegrees(value: Float): Float {
    var v = value % 360f
    if (v < 0f) v += 360f
    return v
}
