# ML Kit (and the Firebase component runtime it uses) creates its registrars by reflection
# through their no-argument constructors; R8 must keep them or every scan fails.
-keep class * implements com.google.firebase.components.ComponentRegistrar { public <init>(); }
-keep class com.google.mlkit.**.*Registrar { public <init>(); }
