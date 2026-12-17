# RocketColibri remote control system #

The RocketColibri application allows you to control a RC model with standard components like ESC and servos from your Android phone.

The RocketColibri RC receivers:

1. [Wifi ServoController](https://bitbucket.org/lschelling/rocketcolibri_wifi_servocontroller), communicats over UDP (over Wifi connection). Runs on Linux embedded systems such as the Raspberry Pi, Linino or any embedded linux board with PWM outputs.
2. Spectrum DSM protocol over USB serial (FTDI converter and others)
3. [HobbyKing Wifi Receiver](http://www.hobbyking.com/hobbyking/store/__21430__Hobbyking_IOS_Android_4CH_WiFi_Receiver.html). This is a 4 channel Wifi receiver available from HobbyKing.
4. [Bluetooth ServoController](https://bitbucket.org/lschelling/rocketcolibri_bluetooth_servocontroller), communicates over bluetooth serial. Runs on any Arduino board with a serial Bluetooth module. PPM and PWM versions available.

## Building

Gradle project (AGP 9.5, Gradle 9.9, compileSdk/targetSdk 37, minSdk 24). Open in Android Studio, or:

    ./gradlew assembleDebug

Local jars (NeoDatis ODB, Jackson, NineOldAndroids) live in `app/libs`.

## ESP32-C3 receiver

Use the **RocketColibri Wifi** protocol with receiver IP `192.168.200.1` and
UDP port `30001`. Match the SSID/password to the board configuration. Connect
to the board's Wi-Fi (on modern Android, disable Autoconnect and use system
Wi-Fi settings, then enable the app's Wi-Fi toggle). Wait for observe mode,
then enable operate mode and move
a widget assigned to a configured servo channel. See the
[MicroPython receiver setup](../servocontroller/esp32_micropython/README.md)
for pin mapping and modern Android connection guidance.

## Linux simulation

Run this app in an Android emulator against the receiver on Unix MicroPython,
without an ESP32. Follow the
[simulation setup](../servocontroller/esp32_micropython/README.md#linux--android-emulator-simulation).
Use a separate model with **RocketColibri Wifi**, receiver IP `10.0.2.2`,
UDP port `30001`, and **Autoconnect disabled**. The Linux launcher handles
UDP telemetry forwarding, emulator controller identity, and the debug-only
local-network permission grant required on API 37+. Release behavior is unchanged.
