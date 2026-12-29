# Preserve generated codecs and their companion lookup, scoped to HabitIsle models.
-keep,allowoptimization,allowobfuscation class com.ibfavas.habitisle.**$$serializer { *; }
-keepclassmembers,allowoptimization @kotlinx.serialization.Serializable class com.ibfavas.habitisle.** {
    static ** Companion;
}

# Glance persists widget class names. State uses PreferencesGlanceStateDefinition
# with explicit string keys, so no application state model is reflected.
-keep,allowoptimization class com.ibfavas.habitisle.HabitIsleWidget { public <init>(); }
-keep,allowoptimization class com.ibfavas.habitisle.HabitIsleWidgetReceiver { public <init>(); }
-keep,allowoptimization class com.ibfavas.habitisle.ReminderReceiver { public <init>(); }
-keep,allowoptimization class com.ibfavas.habitisle.ReminderBootReceiver { public <init>(); }
