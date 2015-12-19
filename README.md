# RocketColibri remote control system #

The RocketColibri application allows you to control a RC model with standard components like ESC and servos from your Android phone.

The RocketColibri supports 3 protocol:

1. [Wifi ServoController](https://bitbucket.org/lschelling/rocketcolibri_wifi_servocontroller), communicats over UDP (over Wifi connection). Runs on Linux embedded systems such as the Raspberry Pi, Linino or any embedded linux board with PWM outputs.
2. [Bluetooth ServoController](https://bitbucket.org/lschelling/rocketcolibri_bluetooth_servocontroller), communicates over bluetooth serial. Runs on any Arduino board with a serial Bluetooth module. PPM and PWM versions available.
3. [HobbyKing Wifi Receiver](http://www.hobbyking.com/hobbyking/store/__21430__Hobbyking_IOS_Android_4CH_WiFi_Receiver.html), no source here because the proprietary protocol is already implemented on the receiver