package io.github.mndl27.teldrive.data.remote

import io.github.mndl27.teldrive.core.network.interceptors.ProfileRequestTag
import retrofit2.Retrofit

internal fun Retrofit.forProfile(profileGeneration: Long?): Retrofit {
    if (profileGeneration == null) return this
    val originalFactory = callFactory()
    val tag = ProfileRequestTag(profileGeneration)
    return newBuilder()
        .callFactory { request ->
            originalFactory.newCall(
                request.newBuilder().tag(ProfileRequestTag::class.java, tag).build(),
            )
        }
        .build()
}
