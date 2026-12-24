package com.barber.salon.presentation.booking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.barber.salon.data.remote.FirestoreService

class BookingViewModelFactory(
    private val firestoreService: FirestoreService
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BookingViewModel::class.java)) {
            return BookingViewModel(firestoreService) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
