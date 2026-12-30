cmake_minimum_required(VERSION 3.22.1)
project(tinyasr_jni)

if(NOT TINYASR_LIB)
    message(FATAL_ERROR "TINYASR_LIB is not set")
endif()
if(NOT TINYASR_INCLUDE)
    message(FATAL_ERROR "TINYASR_INCLUDE is not set")
endif()

add_library(tinyasr STATIC IMPORTED)
set_target_properties(tinyasr PROPERTIES IMPORTED_LOCATION "${TINYASR_LIB}")

add_library(tinyasr_jni SHARED tinyasr_jni.c)
target_include_directories(tinyasr_jni PRIVATE "${TINYASR_INCLUDE}")
find_library(log-lib log)
target_link_libraries(tinyasr_jni tinyasr ${log-lib} dl m)
