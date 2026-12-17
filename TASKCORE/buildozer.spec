[app]
title = TASKCORE
package.name = taskcore
package.domain = org.taskcore
source.dir = .
source.include_exts = py,kv,txt,md
version = 0.1.0
requirements = python3,kivy
orientation = portrait
fullscreen = 0
android.permissions = INTERNET,ACCESS_NETWORK_STATE,POST_NOTIFICATIONS
android.api = 35
android.minapi = 23
android.ndk = 27b
android.accept_sdk_license = True
android.archs = arm64-v8a

[buildozer]
log_level = 2
warn_on_root = 1
