# =====================================================================
# Notlu Hesap — R8 Full Mode Production Rules (120Hz Release Optimized)
# =====================================================================

# Aggressive R8 full-mode optimizations
-allowaccessmodification
-repackageclasses 'o'

# Strip debug/verbose/info logging in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Strip Kotlin parameter/expression null-check string allocations on hot 120Hz paths
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNull(java.lang.Object);
    public static void checkNotNull(java.lang.Object, java.lang.String);
    public static void checkExpressionValueIsNotNull(java.lang.Object, java.lang.String);
    public static void checkNotNullExpressionValue(java.lang.Object, java.lang.String);
    public static void checkReturnedValueIsNotNull(java.lang.Object, java.lang.String, java.lang.String);
    public static void checkFieldIsNotNull(java.lang.Object, java.lang.String, java.lang.String);
    public static void checkParameterIsNotNull(java.lang.Object, java.lang.String);
    public static void checkNotNullParameter(java.lang.Object, java.lang.String);
}

# Preserve AndroidViewModel constructor used reflectively by ViewModelProvider.AndroidViewModelFactory
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}

# Preserve scientific math enum names for JSON/text codecs & state stability
-keep class com.example.domain.math.MathOp {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.example.domain.math.MathFunc {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.example.domain.math.MathConst {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.example.domain.math.AngleMode {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.example.domain.math.KeypadMode {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve Room database, DAO implementations, and entity schema
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class com.example.data.AppDatabase_Impl { *; }
-keep class com.example.data.HistoryDao_Impl { *; }
-keep class com.example.data.LabelArchiveDao_Impl { *; }
-keep class com.example.data.HistoryGroupDao_Impl { *; }
-keep class com.example.data.UserCategoryOverrideDao_Impl { *; }
