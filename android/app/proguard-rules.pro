# ML Kit creates these by name from the manifest. Its own rules keep the classes, but R8's full
# mode (the default since AGP 9) no longer keeps their constructors with them, and the release
# build then crashes in BarcodeScanning.getClient().
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
