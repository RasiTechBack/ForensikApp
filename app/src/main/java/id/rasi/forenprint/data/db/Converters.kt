package id.rasi.forenprint.data.db

import androidx.room.TypeConverter
import id.rasi.forenprint.data.model.ComparisonState
import id.rasi.forenprint.data.model.FingerPosition
import id.rasi.forenprint.data.model.QualityState
import id.rasi.forenprint.data.model.ScaleState

class Converters {
    @TypeConverter fun toFinger(v: String?) = v?.let { FingerPosition.valueOf(it) }
    @TypeConverter fun fromFinger(v: FingerPosition?) = v?.name
    @TypeConverter fun toQuality(v: String?) = v?.let { QualityState.valueOf(it) }
    @TypeConverter fun fromQuality(v: QualityState?) = v?.name
    @TypeConverter fun toScale(v: String?) = v?.let { ScaleState.valueOf(it) }
    @TypeConverter fun fromScale(v: ScaleState?) = v?.name
    @TypeConverter fun toComparison(v: String?) = v?.let { ComparisonState.valueOf(it) }
    @TypeConverter fun fromComparison(v: ComparisonState?) = v?.name
}
