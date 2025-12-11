package com.golok.easydownload.utils

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import com.golok.easydownload.R

object CustomToast {

    enum class Type(val title: String) {
        SUCCESS("Success"),
        ERROR("Error"),
        WARNING("Warning"),
        INFO("Info"),
        DEFAULT("Notification")
    }

    fun show(
        context: Context,
        message: String,
        type: Type = Type.DEFAULT,
        duration: Int = Toast.LENGTH_SHORT,
        showTitle: Boolean = true
    ) {
        try {
            val inflater = LayoutInflater.from(context)
            val layout = inflater.inflate(R.layout.custom_toast_layout, null)

            // Find views safely
            val cardView = layout.findViewById<CardView>(R.id.toast_card)
            val container = layout.findViewById<LinearLayout>(R.id.toast_container)
            val accentBar = layout.findViewById<View>(R.id.toast_accent_bar)
            val iconBackground = layout.findViewById<View>(R.id.toast_icon_background)
            val icon = layout.findViewById<ImageView>(R.id.toast_icon)
            val title = layout.findViewById<TextView>(R.id.toast_title)
            val text = layout.findViewById<TextView>(R.id.toast_text)

            // Set message
            text.text = message

            // Show/hide title
            if (showTitle) {
                title.text = type.title
                title.visibility = View.VISIBLE
            } else {
                title.visibility = View.GONE
            }

            // Set colors and icons based on type
            when (type) {
                Type.SUCCESS -> {
                    icon.setImageResource(R.drawable.ic_check_circle)
                    icon.setColorFilter(ContextCompat.getColor(context, R.color.white))
                    accentBar.setBackgroundColor(ContextCompat.getColor(context, R.color.white))
                    iconBackground.backgroundTintList = ContextCompat.getColorStateList(context, R.color.white)
                    cardView.setCardBackgroundColor(ContextCompat.getColor(context, R.color.success))
                }
                Type.ERROR -> {
                    icon.setImageResource(R.drawable.ic_error)
                    icon.setColorFilter(ContextCompat.getColor(context, R.color.white))
                    accentBar.setBackgroundColor(ContextCompat.getColor(context, R.color.white))
                    iconBackground.backgroundTintList = ContextCompat.getColorStateList(context, R.color.white)
                    cardView.setCardBackgroundColor(ContextCompat.getColor(context, R.color.error))
                }
                Type.WARNING -> {
                    icon.setImageResource(R.drawable.ic_warning)
                    icon.setColorFilter(ContextCompat.getColor(context, R.color.white))
                    accentBar.setBackgroundColor(ContextCompat.getColor(context, R.color.white))
                    iconBackground.backgroundTintList = ContextCompat.getColorStateList(context, R.color.white)
                    cardView.setCardBackgroundColor(ContextCompat.getColor(context, R.color.warning))
                }
                Type.INFO -> {
                    icon.setImageResource(R.drawable.ic_info)
                    icon.setColorFilter(ContextCompat.getColor(context, R.color.white))
                    accentBar.setBackgroundColor(ContextCompat.getColor(context, R.color.white))
                    iconBackground.backgroundTintList = ContextCompat.getColorStateList(context, R.color.white)
                    cardView.setCardBackgroundColor(ContextCompat.getColor(context, R.color.info))
                }
                Type.DEFAULT -> {
                    icon.setImageResource(R.drawable.ic_info)
                    icon.setColorFilter(ContextCompat.getColor(context, R.color.white))
                    accentBar.setBackgroundColor(ContextCompat.getColor(context, R.color.white))
                    iconBackground.backgroundTintList = ContextCompat.getColorStateList(context, R.color.white)
                    cardView.setCardBackgroundColor(ContextCompat.getColor(context, R.color.text_primary))
                }
            }

            @Suppress("DEPRECATION")
            Toast(context).apply {
                setGravity(Gravity.BOTTOM or Gravity.FILL_HORIZONTAL, 0, 100)
                this.duration = duration
                view = layout
            }.show()

        } catch (e: Exception) {
            // Fallback to standard toast if custom toast fails
            Toast.makeText(context, message, duration).show()
        }
    }

    // Convenience methods
    fun success(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT, showTitle: Boolean = true) {
        show(context, message, Type.SUCCESS, duration, showTitle)
    }

    fun error(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT, showTitle: Boolean = true) {
        show(context, message, Type.ERROR, duration, showTitle)
    }

    fun warning(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT, showTitle: Boolean = true) {
        show(context, message, Type.WARNING, duration, showTitle)
    }

    fun info(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT, showTitle: Boolean = true) {
        show(context, message, Type.INFO, duration, showTitle)
    }
}