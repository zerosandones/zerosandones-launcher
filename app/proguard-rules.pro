# ML Kit creates these by name. Its own rule no longer keeps their constructors.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
