package com.android.aquawatch.home

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class HomePresenter(
    private val view: HomeContract.View
) : HomeContract.Presenter {

    private val database = FirebaseDatabase.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var currentSensorName = "main_tank"
    private var waterSensorRef = database.getReference("sensors").child(currentSensorName)
    private var waterSensorListener: ValueEventListener? = null

    override fun startListening() {
        attachListenerForSensor(currentSensorName)
    }

    override fun selectSensor(sensorName: String) {
        val cleanedName = sensorName.trim().lowercase().replace(" ", "_")
        if (cleanedName.isBlank() || cleanedName == currentSensorName) return

        stopListening()
        currentSensorName = cleanedName
        attachListenerForSensor(currentSensorName)
    }

    private fun attachListenerForSensor(sensorName: String) {
        val sensorRef = database.getReference("sensors").child(sensorName)
        waterSensorRef = sensorRef
        if (waterSensorListener != null) return
        waterSensorListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    view.showError("Sensor '$sensorName' has no data yet.")
                    return
                }

                val sensorType = snapshot.child("sensorType").getValue(String::class.java)
                    ?.trim()
                    ?.uppercase()
                    ?: guessSensorType(snapshot)

                val levelText = (snapshot.child("level").getValue(String::class.java)
                    ?: snapshot.child("status").getValue(String::class.java))
                    ?.trim()
                    ?.uppercase()
                    ?: "UNKNOWN"

                val distance = readFloat(snapshot, "distance")
                val explicitPercent = readInt(snapshot, "levelPercent")
                val rawValue = readInt(snapshot, "rawValue")

                val levelPercent = when {
                    explicitPercent != null -> explicitPercent.coerceIn(0, 100)
                    sensorType == "ULTRASONIC" && distance != null -> convertDistanceToPercent(distance)
                    rawValue != null -> convertRawValueToPercent(rawValue)
                    distance != null -> convertDistanceToPercent(distance)
                    else -> statusToFallbackPercent(levelText)
                }

                val distanceForUi = if (sensorType == "ULTRASONIC") distance else null
                view.showWaterData(levelPercent, levelText, sensorType, distanceForUi)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("FirebaseData", "Database read failed: ${error.message}")
                view.showError(error.message)
            }
        }

        // Allow any sensor with available data to be viewed by the same signed-in user.
        // Ownership metadata remains optional and does not block normal multi-sensor use.
        sensorRef.get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.exists()) {
                    view.showError("Sensor '$sensorName' not found in Firebase.")
                    waterSensorListener = null
                    return@addOnSuccessListener
                }

                val uid = auth.currentUser?.uid
                if (uid != null) {
                    database.getReference("users")
                        .child(uid)
                        .child("sensors")
                        .child(sensorName)
                        .setValue(true)
                }

                sensorRef.addValueEventListener(waterSensorListener as ValueEventListener)
            }
            .addOnFailureListener { ex ->
                view.showError("Failed to open sensor '$sensorName': ${ex.message}")
                waterSensorListener = null
            }
    }

    override fun stopListening() {
        waterSensorListener?.let { waterSensorRef.removeEventListener(it) }
        waterSensorListener = null
    }

    private fun convertDistanceToPercent(distanceCm: Float): Int {
        val tankDepthCm = 30f
        return (((tankDepthCm - distanceCm) / tankDepthCm) * 100f).toInt().coerceIn(0, 100)
    }

    private fun convertRawValueToPercent(rawValue: Int): Int {
        // Generic 12-bit ADC mapping for ESP32 water sensor (0..4095)
        return ((rawValue / 4095f) * 100f).toInt().coerceIn(0, 100)
    }

    private fun statusToFallbackPercent(levelText: String): Int {
        return when (levelText) {
            "HIGH" -> 80
            "MEDIUM" -> 50
            "LOW" -> 20
            else -> 0
        }
    }

    private fun guessSensorType(snapshot: DataSnapshot): String {
        return if (snapshot.hasChild("distance")) "ULTRASONIC" else "WATER_SENSOR"
    }

    private fun readFloat(snapshot: DataSnapshot, key: String): Float? {
        return snapshot.child(key).getValue(Float::class.java)
            ?: snapshot.child(key).getValue(Double::class.java)?.toFloat()
    }

    private fun readInt(snapshot: DataSnapshot, key: String): Int? {
        return snapshot.child(key).getValue(Int::class.java)
            ?: snapshot.child(key).getValue(Long::class.java)?.toInt()
            ?: snapshot.child(key).getValue(Double::class.java)?.toInt()
    }
}