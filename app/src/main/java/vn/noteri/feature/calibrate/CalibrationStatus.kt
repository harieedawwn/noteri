package vn.noteri.feature.calibrate

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.model.PenOffset

/** What the saved pen offset does at the screen centre: [dx]/[dy] in px, [finger] when only the finger one is on. */
data class PenStatus(val finger: Boolean, val dx: Float, val dy: Float)

object CalibrationStatus {
    /** Stylus offset wins; the finger one is reported only when the stylus one is off. Null = nothing active. */
    fun of(stylus: PenOffset, finger: PenOffset, centre: Offset): PenStatus? = when {
        !stylus.isIdentity -> PenStatus(false, stylus.shiftX(centre.x, centre.y), stylus.shiftY(centre.x, centre.y))
        !finger.isIdentity -> PenStatus(true, finger.shiftX(centre.x, centre.y), finger.shiftY(centre.x, centre.y))
        else -> null
    }
}

/** Window centre in px: the one reference point every readout (calibration, settings, editor menu) uses. */
@Composable
fun rememberWindowCentre(): Offset {
    val s = LocalWindowInfo.current.containerSize
    return Offset(s.width / 2f, s.height / 2f)
}

/** "Đang bật: ngang +3,5 px, dọc −6,0 px" or "Chưa hiệu chỉnh". */
@Composable
fun penStatusText(stylus: PenOffset, finger: PenOffset): String {
    val s = CalibrationStatus.of(stylus, finger, rememberWindowCentre()) ?: return stringResource(R.string.cal_status_off)
    return stringResource(if (s.finger) R.string.cal_status_finger else R.string.cal_status_on,
        CalibrationSession.signed(s.dx), CalibrationSession.signed(s.dy))
}
