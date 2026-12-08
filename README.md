# Aethra: The Living Dungeon — database + combat engine

    aethra/
      database/schema.sql  database/seed.sql  database/migrations/
      engine/CMakeLists.txt  include/*.h  src/engine.cpp src/main.cpp  tests/engine_tests.cpp
      server/   (Spring Boot API)

## How to build and run

### Database (PostgreSQL 12+)
    createdb aethra
    psql -d aethra -v ON_ERROR_STOP=1 -f database/schema.sql
    psql -d aethra -v ON_ERROR_STOP=1 -f database/seed.sql

### Engine (C++17, CMake 3.14+, no external libraries)
    cd engine
    cmake -S . -B build
    cmake --build build
    cd build && ctest --output-on-failure      # or ./aethra_tests

### Run a turn
    echo '{"attacker":{"name":"Warrior","hp":40,"power":"Slash"},"defender":{"name":"Slime","hp":15},"seed":42}' | ./aethra
