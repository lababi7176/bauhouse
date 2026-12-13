package com.example.di

import android.content.Context
import com.example.R
import com.example.data.repository.AuthRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.CatalogRepository
import com.example.data.repository.DogRepository
import com.example.data.repository.UserRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage

class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    val databaseId: String = appContext.getString(R.string.firestore_database_id)

    val auth: FirebaseAuth = Firebase.auth

    val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)

    val storage: FirebaseStorage = Firebase.storage

    val authRepository: AuthRepository by lazy {
        AuthRepository(auth = auth)
    }

    val userRepository: UserRepository by lazy {
        UserRepository(db = firestore, auth = auth)
    }

    val dogRepository: DogRepository by lazy {
        DogRepository(db = firestore, storage = storage, auth = auth)
    }

    val catalogRepository: CatalogRepository by lazy {
        CatalogRepository(db = firestore, auth = auth)
    }

    val bookingRepository: BookingRepository by lazy {
        BookingRepository(db = firestore, storage = storage, auth = auth)
    }
}
