package com.passbolt.mobile.android.commontest.urimatcher

import com.passbolt.mobile.android.common.urimatcher.PublicSuffixChecker

class TestPublicSuffixChecker : PublicSuffixChecker {
    override fun isPublicSuffix(host: String): Boolean = host in PUBLIC_SUFFIXES

    private companion object {
        private val PUBLIC_SUFFIXES = setOf("com", "co.uk", "com.pl", "github.io", "s3.amazonaws.com", "intranet")
    }
}
