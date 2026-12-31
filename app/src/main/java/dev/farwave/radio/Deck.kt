package dev.farwave.radio

import kotlin.math.*

/** Coordinates shared by the drawn face, gesture targets and accessibility bounds. */
internal class Deck(
    val width: Float, val height: Float,
    private val left: Float, top: Float, right: Float, bottom: Float,
    val landscape: Boolean
) {
    private val w = width - left - right
    private val h = height - top - bottom
    private val compact = (h/810f).coerceIn(.77f,1f)
    private val center = top + h/2
    val glassWidth = if (landscape) w*.295f else 360f
    val glassLeft = if (landscape) left+w*.041f else left+(w-glassWidth)/2
    val glassHeight = if (landscape) min(h*.64f,w*.32f) else (h*.205f).coerceIn(132f,194f)
    val header = if (landscape) center-glassHeight/2-36f else max(top+27f,height*.073f)
    val glassTop = if (landscape) center-glassHeight/2 else max(header+43f*compact,height*.139f)
    // The wider grille grows to the left, keeping its right edge clear of the wheel.
    private val grilleLeft = glassLeft + glassWidth + w*.043f
    val grilleWidth = if (landscape) left+w*.845f-grilleLeft else 350f
    val grilleX = if (landscape) grilleLeft+grilleWidth/2 else left+w/2
    val grilleTop = if (landscape) glassTop else glassTop+glassHeight+31f*compact
    val switchX = if (landscape) left+w*.914f else glassLeft+glassWidth-21f
    val gearX = switchX-60f
    val wheelX = left+w*(if (landscape) .914f else .5f)
    val wheelY = if (landscape) center else height-bottom-126f*compact
    val grilleBottom = if (landscape) glassTop+glassHeight else wheelY-97f*compact
    val wheelScale = if (landscape) (w*.17f/272f).coerceIn(.47f,.62f) else .8f
    // Keep the full swipe distance and touch target for the smaller portrait wheel.
    val wheelPitch = if (landscape) Tuning.pitch*wheelScale else Tuning.pitch
    val wheelHitWidth = if (landscape) min(84f,w*.128f) else 272f
    val wheelHitHeight = if (landscape) 272f*wheelScale+38f else 70f
}
