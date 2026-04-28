package com.android.aquawatch.home

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.android.aquawatch.R
import com.android.aquawatch.Alerts.AlertsActivity
import com.android.aquawatch.profile.ProfileActivity
import java.util.Locale

class HomeActivity : AppCompatActivity(), HomeContract.View {

    private lateinit var presenter: HomePresenter
    private lateinit var tvWater: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvStatus: TextView
    private lateinit var etSensorName: EditText
    private lateinit var btnSearchSensor: Button
    private lateinit var tvLedLow: TextView
    private lateinit var tvLedMedium: TextView
    private lateinit var tvLedHigh: TextView
    private lateinit var btnProfile: Button
    private lateinit var btnAlerts: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        presenter = HomePresenter(this)

        tvWater = findViewById(R.id.tvWaterLevel)
        progressBar = findViewById(R.id.progressWater)
        tvStatus = findViewById(R.id.tvStatus)
        etSensorName = findViewById(R.id.etSensorName)
        btnSearchSensor = findViewById(R.id.btnSearchSensor)
        tvLedLow = findViewById(R.id.tvLedLow)
        tvLedMedium = findViewById(R.id.tvLedMedium)
        tvLedHigh = findViewById(R.id.tvLedHigh)
        btnProfile = findViewById(R.id.btnProfile)
        btnAlerts = findViewById(R.id.btnAlerts)
        etSensorName.setText("main_tank")

        btnSearchSensor.setOnClickListener {
            val sensorName = etSensorName.text.toString().trim()
            if (sensorName.isBlank()) {
                Toast.makeText(this, "Please enter sensor name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            presenter.selectSensor(sensorName)
            Toast.makeText(this, "Searching sensor: $sensorName", Toast.LENGTH_SHORT).show()
        }

        // Connect to Firebase for real-time ESP32 data right away
        presenter.startListening()

        btnProfile.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        btnAlerts.setOnClickListener {
            startActivity(Intent(this, AlertsActivity::class.java))
        }
    }

    override fun showWaterData(levelPercent: Int, status: String, sensorType: String, distanceCm: Float?) {
        val sensorLabel = sensorType.uppercase(Locale.US)
        if (distanceCm != null) {
            val distanceText = String.format(Locale.US, "%.1f", distanceCm)
            tvWater.text = "Water Level: $levelPercent% ($distanceText cm)"
        } else {
            tvWater.text = "Water Level: $levelPercent%"
        }
        tvStatus.text = "Status: $status ($sensorLabel)"
        progressBar.progress = levelPercent
        updateLedIndicators(status)
    }

    override fun showError(message: String) {
        tvStatus.text = "Status: ERROR"
        Toast.makeText(this, "Firebase error: $message", Toast.LENGTH_LONG).show()
    }

    private fun updateLedIndicators(status: String) {
        val normalized = status.uppercase(Locale.US)
        tvLedLow.alpha = if (normalized == "LOW") 1f else 0.25f
        tvLedMedium.alpha = if (normalized == "MEDIUM") 1f else 0.25f
        tvLedHigh.alpha = if (normalized == "HIGH") 1f else 0.25f
    }

    override fun onDestroy() {
        presenter.stopListening()
        super.onDestroy()
    }
}