cmake_minimum_required(VERSION 3.22.1)
project(listenlab_audio CXX)

# Bit-perfect outputs that Android's own audio path can't give: an exclusive
# AAudio stream to the phone's DAC, and a USB Audio Class driver of the app's own.
add_library(listenlab_audio SHARED aaudio_out.cpp usb_iso.cpp)
target_compile_features(listenlab_audio PRIVATE cxx_std_17)
target_compile_options(listenlab_audio PRIVATE -Wall -Wextra -O2 -fvisibility=hidden)
target_link_libraries(listenlab_audio aaudio log dl)
# 16 KB pages (Android 15 devices): the library must load on them too.
target_link_options(listenlab_audio PRIVATE "-Wl,-z,max-page-size=16384")
# Windows short-path expansion (CLANG_~1.EXE when SDK path has spaces) strips "++" from argv[0],
# causing Clang to link in C mode and omit libc++ (-static-libstdc++). Force C++ driver mode.
if(CMAKE_CXX_COMPILER_ID MATCHES "Clang")
    target_link_options(listenlab_audio PRIVATE "--driver-mode=g++")
endif()
