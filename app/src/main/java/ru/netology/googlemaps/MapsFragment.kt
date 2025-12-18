package ru.netology.googlemaps

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.maps.android.ktx.awaitMap
import com.google.maps.android.ktx.model.cameraPosition
import kotlinx.coroutines.launch
import ru.netology.googlemaps.data.AppDb
import ru.netology.googlemaps.data.PointEntity
import ru.netology.googlemaps.data.PointRepository
import ru.netology.googlemaps.viewmodel.PointsViewModel
import ru.netology.googlemaps.viewmodel.PointsViewModelFactory

class MapsFragment : Fragment(R.layout.fragment_maps) {

    private lateinit var googleMap: GoogleMap
    private val markersById = mutableMapOf<Long, Marker>()

    private val viewModel by viewModels<PointsViewModel> {
        PointsViewModelFactory(
            PointRepository(AppDb.getInstance(requireContext()).pointDao())
        )
    }

    private val requestPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
            if (granted) enableMyLocation()
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // кнопка "Все точки"
        view.findViewById<View>(R.id.openPoints).setOnClickListener {
            findNavController().navigate(R.id.action_mapsFragment_to_pointsFragment)
        }

        val mapFragment =
            childFragmentManager.findFragmentById(R.id.map) as SupportMapFragment

        viewLifecycleOwner.lifecycleScope.launch {
            googleMap = mapFragment.awaitMap()

            setupMapUi()
            setupPermissions()

            setupCreatePointByMapClick()
            setupEditDeleteByMarkerClick()
            observePointsAndRenderMarkers()

            focusFromListIfNeeded()
        }
    }


    private fun setupMapUi() {
        googleMap.apply {
            isTrafficEnabled = true
            isBuildingsEnabled = true
            uiSettings.apply {
                isZoomControlsEnabled = true
                setAllGesturesEnabled(true)
            }
        }

        val start = LatLng(55.7558, 37.6173)
        googleMap.moveCamera(
            CameraUpdateFactory.newCameraPosition(
                cameraPosition {
                    target(start)
                    zoom(10f)
                }
            )
        )
    }

    private fun setupCreatePointByMapClick() {
        googleMap.setOnMapClickListener { latLng ->
            showCreateDialog(latLng)
        }
    }

    private fun setupEditDeleteByMarkerClick() {
        googleMap.setOnMarkerClickListener { marker ->
            val id = marker.tag as? Long ?: return@setOnMarkerClickListener false
            showEditDeleteDialog(id)
            true
        }
    }

    private fun observePointsAndRenderMarkers() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.points.collect { points ->
                    renderMarkers(points)
                }
            }
        }
    }

    private fun renderMarkers(points: List<PointEntity>) {
        val ids = points.map { it.id }.toSet()

        // удалить маркеры, которых больше нет
        val it = markersById.iterator()
        while (it.hasNext()) {
            val (id, marker) = it.next()
            if (id !in ids) {
                marker.remove()
                it.remove()
            }
        }

        points.forEach { p ->
            val pos = LatLng(p.lat, p.lng)
            val existing = markersById[p.id]

            val options = MarkerOptions()
                .position(pos)
                .title(p.title)
                .snippet(p.description ?: "")
                .icon(BitmapDescriptorFactory.defaultMarker())

            if (existing == null) {
                val marker = googleMap.addMarker(options)
                marker?.let {
                    it.tag = p.id
                    markersById[p.id] = it
                }
            } else {
                existing.position = pos
                existing.title = p.title
                existing.snippet = p.description ?: ""
                existing.setIcon(BitmapDescriptorFactory.defaultMarker())
            }
        }
    }

    private suspend fun focusFromListIfNeeded() {
        val pointId = arguments?.getLong("pointId") ?: 0L
        if (pointId == 0L) return

        val p = viewModel.getById(pointId) ?: return
        val latLng = LatLng(p.lat, p.lng)

        googleMap.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                cameraPosition {
                    target(latLng)
                    zoom(15f)
                }
            ),
            1200,
            null
        )

        // чтобы не прыгало повторно при пересоздании
        arguments = bundleOf("pointId" to 0L)
    }

    private fun showCreateDialog(latLng: LatLng) {
        val titleEt = EditText(requireContext()).apply {
            hint = "Название"
            inputType = InputType.TYPE_CLASS_TEXT
        }
        val descEt = EditText(requireContext()).apply {
            hint = "Описание"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 20, 50, 0)
            addView(titleEt)
            addView(descEt)
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Создать точку")
            .setView(container)
            .setPositiveButton("Сохранить") { _, _ ->
                val title = titleEt.text.toString().trim()
                val desc = descEt.text.toString().trim().ifBlank { null }

                if (title.isBlank()) {
                    Toast.makeText(requireContext(), "Название обязательно", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                viewModel.add(title, desc, latLng.latitude, latLng.longitude)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showEditDeleteDialog(id: Long) {
        val marker = markersById[id]

        val titleEt = EditText(requireContext()).apply {
            hint = "Название"
            setText(marker?.title.orEmpty())
        }
        val descEt = EditText(requireContext()).apply {
            hint = "Описание"
            setText(marker?.snippet.orEmpty())
        }

        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 20, 50, 0)
            addView(titleEt)
            addView(descEt)
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Точка")
            .setView(container)
            .setPositiveButton("Сохранить") { _, _ ->
                val title = titleEt.text.toString().trim()
                val desc = descEt.text.toString().trim().ifBlank { null }

                if (title.isBlank()) {
                    Toast.makeText(requireContext(), "Название обязательно", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val pos = marker?.position ?: return@setPositiveButton

                viewModel.update(
                    PointEntity(
                        id = id,
                        title = title,
                        description = desc,
                        lat = pos.latitude,
                        lng = pos.longitude
                    )
                )
            }
            .setNeutralButton("Удалить") { _, _ ->
                val pos = marker?.position ?: return@setNeutralButton

                viewModel.delete(
                    PointEntity(
                        id = id,
                        title = marker?.title.orEmpty(),
                        description = marker?.snippet,
                        lat = pos.latitude,
                        lng = pos.longitude
                    )
                )
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun setupPermissions() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED -> enableMyLocation()

            shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) -> {
                Toast.makeText(
                    requireContext(),
                    "Разреши геолокацию для кнопки 'Моё местоположение'",
                    Toast.LENGTH_SHORT
                ).show()
                requestPermissionsLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
            }

            else -> requestPermissionsLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableMyLocation() {
        googleMap.isMyLocationEnabled = true
        googleMap.uiSettings.isMyLocationButtonEnabled = true
    }
}