package id.rasi.forenprint.util

import android.content.Context
import id.rasi.forenprint.R
import id.rasi.forenprint.data.model.FingerPosition

object FingerLabels {
    fun all(): List<FingerPosition> = FingerPosition.entries.filter { it != FingerPosition.UNKNOWN } + FingerPosition.UNKNOWN

    fun label(context: Context, pos: FingerPosition): String = context.getString(
        when (pos) {
            FingerPosition.THUMB_R -> R.string.finger_thumb_r
            FingerPosition.INDEX_R -> R.string.finger_index_r
            FingerPosition.MIDDLE_R -> R.string.finger_middle_r
            FingerPosition.RING_R -> R.string.finger_ring_r
            FingerPosition.LITTLE_R -> R.string.finger_little_r
            FingerPosition.THUMB_L -> R.string.finger_thumb_l
            FingerPosition.INDEX_L -> R.string.finger_index_l
            FingerPosition.MIDDLE_L -> R.string.finger_middle_l
            FingerPosition.RING_L -> R.string.finger_ring_l
            FingerPosition.LITTLE_L -> R.string.finger_little_l
            FingerPosition.UNKNOWN -> R.string.finger_unknown
        }
    )
}
