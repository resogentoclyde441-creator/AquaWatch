package com.android.aquawatch.profile

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class ProfilePresenter(private val view: ProfileContract.View) : ProfileContract.Presenter {

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase
        .getInstance("https://esp32-android-project-423ca-default-rtdb.firebaseio.com/")
        .reference

    override fun loadProfile() {
        val user = auth.currentUser
        if (user == null) {
            view.showError("No user logged in")
            view.navigateToWelcome()
            return
        }

        database.child("users").child(user.uid).get()
            .addOnSuccessListener { snapshot ->
                val name = snapshot.child("name").getValue(String::class.java) ?: ""
                val email = snapshot.child("email").getValue(String::class.java) ?: user.email.orEmpty()

                // Count owned sensors: /users/{uid}/sensors/{sensorName} = true
                database.child("users").child(user.uid).child("sensors").get()
                    .addOnSuccessListener { sensorsSnapshot ->
                        val sensorsCount = sensorsSnapshot.childrenCount
                        view.showProfileData(name, email, sensorsCount.toInt())
                    }
                    .addOnFailureListener {
                        view.showProfileData(name, email, 0)
                    }
            }
            .addOnFailureListener { e ->
                view.showError("Failed to load profile: ${e.message}")
            }
    }

    override fun saveProfile(name: String, email: String) {
        val user = auth.currentUser
        if (user == null) {
            view.showError("No user logged in")
            return
        }

        if (name.isEmpty() || email.isEmpty()) {
            view.showError("Name and Email are required")
            return
        }

        val updates = mapOf(
            "name" to name,
            "email" to email
        )

        database.child("users").child(user.uid).updateChildren(updates)
            .addOnSuccessListener {
                view.showSuccess("Profile updated")
            }
            .addOnFailureListener { e ->
                view.showError("Failed to update profile: ${e.message}")
            }
    }

    override fun logout() {
        auth.signOut()
        view.showSuccess("Logged out")
        view.navigateToWelcome()
    }
}
