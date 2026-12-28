LOCAL_PATH:= $(call my-dir)
include $(CLEAR_VARS)
LOCAL_MODULE:= libtermux
LOCAL_SRC_FILES:= termux.c
# Páginas de 16 KB, exigidas por aparelhos novos com Android 15 ou superior.
LOCAL_LDFLAGS:= -Wl,-z,max-page-size=16384
include $(BUILD_SHARED_LIBRARY)
