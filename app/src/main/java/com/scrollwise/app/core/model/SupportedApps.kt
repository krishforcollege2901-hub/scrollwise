package com.scrollwise.app.core.model

object SupportedApps {
    const val INSTAGRAM = "com.instagram.android"
    const val INSTAGRAM_LITE = "com.instagram.lite"
    const val YOUTUBE = "com.google.android.youtube"
    const val FACEBOOK = "com.facebook.katana"
    const val FACEBOOK_LITE = "com.facebook.lite"
    const val SNAPCHAT = "com.snapchat.android"
    val TIKTOK = setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")

    fun displayName(pkg: String): String = when (pkg) {
        INSTAGRAM, INSTAGRAM_LITE -> "Instagram"
        YOUTUBE -> "YouTube"
        FACEBOOK, FACEBOOK_LITE -> "Facebook"
        SNAPCHAT -> "Snapchat"
        in TIKTOK -> "TikTok"
        else -> pkg
    }
}
