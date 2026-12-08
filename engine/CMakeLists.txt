cmake_minimum_required(VERSION 3.14)
project(AethraEngine VERSION 0.1 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

if(NOT CMAKE_BUILD_TYPE AND NOT CMAKE_CONFIGURATION_TYPES)
  set(CMAKE_BUILD_TYPE Release)
endif()

# Core logic (no I/O): everything except main.cpp, so tests can link it too.
add_library(aethra_core STATIC src/engine.cpp)
target_include_directories(aethra_core PUBLIC ${CMAKE_CURRENT_SOURCE_DIR}/include)
if(NOT MSVC)
  target_compile_options(aethra_core PUBLIC -Wall -Wextra -Wpedantic)
endif()

# JSON-over-stdin/stdout command line tool.
add_executable(aethra src/main.cpp)
target_link_libraries(aethra PRIVATE aethra_core)

# Unit tests (run with `ctest --output-on-failure`).
enable_testing()
add_executable(aethra_tests tests/engine_tests.cpp)
target_link_libraries(aethra_tests PRIVATE aethra_core)
add_test(NAME aethra_unit_tests COMMAND aethra_tests)
