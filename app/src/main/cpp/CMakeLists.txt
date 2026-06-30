cmake_minimum_required(VERSION 3.22.1)
project("llama-bridge")

# When compiling with the true llama.cpp library, uncomment the following line
# add_subdirectory(llama.cpp)

add_library(${CMAKE_PROJECT_NAME} SHARED
    llama-bridge.cpp
)

target_link_libraries(${CMAKE_PROJECT_NAME}
    android
    log
    # llama # (Link against the llama.cpp library once it's added)
)
