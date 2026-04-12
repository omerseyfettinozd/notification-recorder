package com.omer.bildirimkaydedici.adapter

import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.omer.bildirimkaydedici.R
import com.omer.bildirimkaydedici.room.NotificationEntity
import java.util.Date

class NotificationAdapter : RecyclerView.Adapter<NotificationAdapter.ViewHolder>() {

    private var notifications: List<NotificationEntity> = emptyList()

    fun setNotifications(list: List<NotificationEntity>) {
        this.notifications = list
        notifyDataSetChanged()
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvPackage: TextView = view.findViewById(R.id.tvPackage)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvText: TextView = view.findViewById(R.id.tvText)
        val tvTime: TextView = view.findViewById(R.id.tvTime)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notification, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = notifications[position]
        
        holder.tvPackage.text = item.packageName
        holder.tvTitle.text = item.title
        holder.tvText.text = item.text
        
        val dateString = DateFormat.format("dd MMM yyyy, HH:mm", Date(item.postTime)).toString()
        holder.tvTime.text = dateString
    }

    override fun getItemCount() = notifications.size
}
