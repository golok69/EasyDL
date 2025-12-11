package com.golok.easydownload.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Platform(
    val name: String,
    val icon: Int,
    val color: String
) : Parcelable