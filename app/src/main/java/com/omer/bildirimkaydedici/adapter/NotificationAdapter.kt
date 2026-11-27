package com.omer.bildirimkaydedici.adapter

import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.omer.bildirimkaydedici.R
import com.omer.bildirimkaydedici.room.NotificationEntity
import com.omer.bildirimkaydedici.util.NotificationFilter
import java.util.Date

class NotificationAdapter(
    private val onCopyClick: (NotificationEntity) -> Unit,
    private val onDeleteClick: (NotificationEntity) -> Unit
) : ListAdapter<NotificationEntity, NotificationAdapter.ViewHolder>(DIFF_CALLBACK) {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvAppBadge: TextView = view.findViewById(R.id.tvAppBadge)
        val tvPackage: TextView = view.findViewById(R.id.tvPackage)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvText: TextView = view.findViewById(R.id.tvText)
        val tvTime: TextView = view.findViewById(R.id.tvTime)
        val btnCopy: MaterialButton = view.findViewById(R.id.btnCopy)
        val btnDelete: MaterialButton = view.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notification, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        holder.tvAppBadge.text = NotificationFilter.friendlyAppName(item.packageName)
        holder.tvPackage.text = item.packageName
        holder.tvTitle.text = item.title
        holder.tvText.text = item.text
        holder.tvTime.text = DateFormat.format("dd MMM, HH:mm", Date(item.postTime)).toString()

        holder.btnCopy.setOnClickListener { onCopyClick(item) }
        holder.btnDelete.setOnClickListener { onDeleteClick(item) }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<NotificationEntity>() {
            override fun areItemsTheSame(oldItem: NotificationEntity, newItem: NotificationEntity): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: NotificationEntity, newItem: NotificationEntity): Boolean {
                return oldItem == newItem
            }
        }
    }
}
