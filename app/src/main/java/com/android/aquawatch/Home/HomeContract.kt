package com.android.aquawatch.home

interface HomeContract {

    interface View {
        fun showWaterData(levelPercent: Int, status: String, sensorType: String, distanceCm: Float?)
        fun showError(message: String)
    }

    interface Presenter {
        fun startListening()
        fun selectSensor(sensorName: String)
        fun stopListening()
    }
}