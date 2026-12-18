package com.ptkdrake.valime.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.ptkdrake.valime.R

/**
 * The "Valime" header wordmark: the letters in the theme's accent, the star over the i in gold.
 *
 * The letters are a pure-white alpha mask, so tinting them is lossless; the star is a second image
 * of the same size laid on top untinted, so it stays gold whatever accent the viewer picks, as it
 * does on the launcher icon. Shared so the phone and television headers cannot drift apart.
 * Both images come from scripts/generate_brand_art.py.
 */
@Composable
fun ValimeWordmark(modifier: Modifier = Modifier) {
    Box(modifier) {
        Image(
            painter = painterResource(R.drawable.valime_header_wordmark),
            contentDescription = stringResource(R.string.app_name),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
        )
        Image(
            painter = painterResource(R.drawable.valime_header_wordmark_star),
            contentDescription = null,
        )
    }
}
