# Keep Bluetooth reflection helper safe if minified
-keepclassmembers class android.bluetooth.BluetoothDevice {
    public int getBatteryLevel();
}
