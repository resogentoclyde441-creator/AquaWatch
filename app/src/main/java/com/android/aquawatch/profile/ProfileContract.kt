package com.android.aquawatch.profile

interface ProfileContract {
    interface View {
        fun showProfileData(name: String, email: String, sensorsCount: Int)
        fun showError(message: String)
        fun showSuccess(message: String)
        fun navigateToWelcome()
    }

    interface Presenter {
        fun loadProfile()
        fun saveProfile(name: String, email: String)
        fun logout()
    }
}
