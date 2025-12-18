package ru.netology.googlemaps

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import ru.netology.googlemaps.data.AppDb
import ru.netology.googlemaps.data.PointRepository
import ru.netology.googlemaps.viewmodel.PointsViewModel
import ru.netology.googlemaps.viewmodel.PointsViewModelFactory

class PointsFragment : Fragment(R.layout.fragment_points) {

    private val viewModel by viewModels<PointsViewModel> {
        PointsViewModelFactory(
            PointRepository(
                AppDb.getInstance(requireContext()).pointDao()
            )
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val list = view.findViewById<RecyclerView>(R.id.list)

        val adapter = PointsAdapter { point ->
            findNavController().navigate(
                R.id.action_pointsFragment_to_mapsFragment,
                bundleOf("pointId" to point.id)
            )
        }

        list.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.points.collect { points ->
                    adapter.submitList(points)
                }
            }
        }
    }
}