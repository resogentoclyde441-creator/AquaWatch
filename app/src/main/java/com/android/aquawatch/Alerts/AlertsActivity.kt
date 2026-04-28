package com.android.aquawatch.Alerts

import android.graphics.Color
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.android.aquawatch.R
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlertsActivity : AppCompatActivity() {

    private val database = FirebaseDatabase.getInstance()
    private val sensorsRef = database.getReference("sensors")

    private var lastMainStatus: String? = null
    private var lastSecondStatus: String? = null

    private lateinit var tvMainStatus: TextView
    private lateinit var tvMainDetails: TextView
    private lateinit var tvSecondStatus: TextView
    private lateinit var tvSecondDetails: TextView
    private lateinit var notificationContainer: LinearLayout

    private val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    private val mainListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
            renderSensor(snapshot, isMain = true)
        }

        override fun onCancelled(error: DatabaseError) {
            // Keep UI stable; no need to spam UI if cancelled.
        }
    }

    private val secondListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
            renderSensor(snapshot, isMain = false)
        }

        override fun onCancelled(error: DatabaseError) {
            // Keep UI stable; no need to spam UI if cancelled.
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_alerts)

        supportActionBar?.title = "Alerts"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        tvMainStatus = findViewById(R.id.tvMainStatus)
        tvMainDetails = findViewById(R.id.tvMainDetails)
        tvSecondStatus = findViewById(R.id.tvSecondStatus)
        tvSecondDetails = findViewById(R.id.tvSecondDetails)
        notificationContainer = findViewById(R.id.notificationContainer)

        // Listen to both sensor nodes (for your single ESP32 combined sketch).
        sensorsRef.child("main_tank").addValueEventListener(mainListener)
        sensorsRef.child("second_tank").addValueEventListener(secondListener)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        sensorsRef.child("main_tank").removeEventListener(mainListener)
        sensorsRef.child("second_tank").removeEventListener(secondListener)
    }

    private fun renderSensor(snapshot: DataSnapshot, isMain: Boolean) {
        if (!snapshot.exists()) return

        val status = snapshot.child("level").getValue(String::class.java)
            ?.trim()
            ?.uppercase(Locale.US)
            ?: "UNKNOWN"

        val levelPercent = snapshot.child("levelPercent").getValue(Int::class.java) ?: run {
            val distance = snapshot.child("distance").getValue(Double::class.java)?.toFloat()
            val raw = snapshot.child("rawValue").getValue(Int::class.java)
            when {
                distance != null -> ((30f - distance) / 30f * 100f).toInt().coerceIn(0, 100)
                raw != null -> ((raw / 4095f) * 100f).toInt().coerceIn(0, 100)
                else -> 0
            }
        }

        val sensorType = snapshot.child("sensorType").getValue(String::class.java)
            ?.trim()
            ?.uppercase(Locale.US)
            ?: if (snapshot.hasChild("distance")) "ULTRASONIC" else "WATER_SENSOR"

        val details = when (sensorType) {
            "ULTRASONIC" -> {
                val distance = snapshot.child("distance").getValue(Double::class.java)?.toFloat()
                    ?: snapshot.child("distance").getValue(Float::class.java)
                if (distance != null) {
                    "Water Level: $levelPercent% (${format1(distance)} cm)"
                } else {
                    "Water Level: $levelPercent%"
                }
            }
            else -> {
                val rawValue = snapshot.child("rawValue").getValue(Int::class.java)
                val rawText = if (rawValue != null) " (raw=$rawValue)" else ""
                "Water Level: $levelPercent%$rawText"
            }
        }

        applyStatusUi(status, if (isMain) tvMainStatus else tvSecondStatus, details, if (isMain) tvMainDetails else tvSecondDetails)

        // Add a notification only when status changes.
        val last = if (isMain) lastMainStatus else lastSecondStatus
        if (last != status) {
            val sensorLabel = if (isMain) "Main Tank" else "Second Tank"
            val now = formatter.format(Date())

            val message = when (status) {
                "LOW" -> "$now - $sensorLabel: Water level dropped to LOW."
                "MEDIUM" -> "$now - $sensorLabel: Water level dropped to MEDIUM."
                "HIGH" -> "$now - $sensorLabel: Water level is back to HIGH."
                else -> "$now - $sensorLabel: Status changed to $status."
            }
            addNotification(message)

            if (isMain) lastMainStatus = status else lastSecondStatus = status
        }
    }

    private fun applyStatusUi(
        status: String,
        statusView: TextView,
        detailsText: String,
        detailsView: TextView
    ) {
        val (color, label) = when (status) {
            "HIGH" -> Color.parseColor("#00E676") to "HIGH"
            "MEDIUM" -> Color.parseColor("#FFD600") to "MEDIUM"
            "LOW" -> Color.parseColor("#FF4C4C") to "LOW"
            else -> Color.parseColor("#9E9E9E") to status
        }
        statusView.text = "Status: $label"
        statusView.setTextColor(color)
        detailsView.text = detailsText
    }

    private fun addNotification(message: String) {
        // Keep it simple: append a new text item and limit to last 10.
        val item = TextView(this).apply {
            text = message
            textSize = 13f
            setTextColor(Color.parseColor("#1F1F1F"))
            setPadding(12, 10, 12, 10)
            setBackgroundColor(Color.parseColor("#EAF4FF"))
        }

        notificationContainer.addView(item, 0)
        while (notificationContainer.childCount > 10) {
            notificationContainer.removeViewAt(notificationContainer.childCount - 1)
        }
    }

    private fun format1(value: Float): String {
        return String.format(Locale.US, "%.1f", value)
    }
}

