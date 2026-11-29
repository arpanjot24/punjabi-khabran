#!/bin/sh
# Fetches the llama.cpp source the app's on-device AI is built with (version b12343), into third_party/llama.cpp.
set -e
cd "$(dirname "$0")/.."
curl -sL -o /tmp/llama.tar.gz https://github.com/ggml-org/llama.cpp/archive/refs/tags/b12343.tar.gz
mkdir -p third_party && tar -xzf /tmp/llama.tar.gz -C third_party
rm -rf third_party/llama.cpp && mv third_party/llama.cpp-b12343 third_party/llama.cpp
echo "llama.cpp b12343 is in third_party/llama.cpp"
