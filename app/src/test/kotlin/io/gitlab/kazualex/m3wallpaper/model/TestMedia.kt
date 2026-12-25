// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

/** A file of the library, of 1 MB instead of 4. */
fun testMedia(
    id: String,
    kind: MediaKind = MediaKind.Image,
    codec: Codec? = if (kind == MediaKind.Image) Codec.WebP else Codec.Hevc,
    recipe: Recipe = Recipe(Quality.Balanced)
) = Media(
    id = id,
    name = "Name of $id",
    kind = kind,
    original = Original(
        "content://pictures/$id",
        if (kind ==
            MediaKind.Animated
        ) {
            "GIF"
        } else {
            "JPEG"
        },
        4_000_000,
        "hash $id"
    ),
    file = "$id-file",
    bytes = 1_000_000,
    codec = codec,
    recipe = recipe,
    durationMillis = if (kind == MediaKind.Image) 0 else 65_000
)
