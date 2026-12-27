# Hardware Inspector — development prototype

Read-only Android hardware discovery. No ESP32, CAN transmission, root, camera opening or firmware changes required. Camera2 enumeration does not establish rear camera frame access; proprietary MCU video paths may not appear. USB enumeration does not open devices. No VIN, serial number or network upload is collected. Share exports JSON via Android's share sheet.

Build with JDK 17, Android SDK 35 and Gradle 8.9: `gradle :app:assembleDebug` from this directory. No wrapper is included yet. Debug APK: `app/build/outputs/apk/debug/app-debug.apk`. Android 6+ baseline; compatibility and build not yet verified. Target SDK 35 keeps lint target checks enabled; minSdk 23 remains unchanged. Legacy head-unit compatibility must be tested.

Test only while parked. Record the MCU version separately from system settings. Compare camera enumeration with reverse disengaged and engaged only when safely stationary. Do not interfere with the original reverse display. Steering angle and vehicle speed are optional future inputs; their availability is unverified.
