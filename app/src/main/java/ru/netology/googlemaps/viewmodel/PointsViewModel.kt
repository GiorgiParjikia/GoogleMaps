package ru.netology.googlemaps.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.netology.googlemaps.data.PointEntity
import ru.netology.googlemaps.data.PointRepository

class PointsViewModel(
    private val repository: PointRepository
) : ViewModel() {

    val points = repository.points.stateIn(
        viewModelScope,
        SharingStarted.Lazily,
        emptyList()
    )

    fun add(title: String, description: String?, lat: Double, lng: Double) {
        viewModelScope.launch {
            repository.add(title, description, lat, lng)
        }
    }

    fun update(point: PointEntity) {
        viewModelScope.launch {
            repository.update(point)
        }
    }

    fun delete(point: PointEntity) {
        viewModelScope.launch {
            repository.delete(point)
        }
    }

    suspend fun getById(id: Long) = repository.getById(id)

}
