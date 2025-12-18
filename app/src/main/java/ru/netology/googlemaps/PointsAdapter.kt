package ru.netology.googlemaps

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import ru.netology.googlemaps.data.PointEntity

class PointsAdapter(
    private val onClick: (PointEntity) -> Unit
) : ListAdapter<PointEntity, PointsAdapter.VH>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_point, parent, false)
        return VH(view, onClick)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position))
    }

    class VH(
        itemView: View,
        private val onClick: (PointEntity) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val title: TextView = itemView.findViewById(R.id.title)
        private val desc: TextView = itemView.findViewById(R.id.desc)
        private val coords: TextView = itemView.findViewById(R.id.coords)

        fun bind(item: PointEntity) {
            title.text = item.title
            desc.text = item.description ?: ""
            coords.text = "${item.lat}, ${item.lng}"

            itemView.setOnClickListener { onClick(item) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<PointEntity>() {
        override fun areItemsTheSame(oldItem: PointEntity, newItem: PointEntity) =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: PointEntity, newItem: PointEntity) =
            oldItem == newItem
    }
}