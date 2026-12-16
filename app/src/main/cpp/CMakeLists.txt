cmake_minimum_required(VERSION 3.22.1)
project(gainly C)

add_library(gainly SHARED usb_reset.c)

# NDK r27 still links with 4 KB alignment; 16 KB devices need these.
target_link_options(gainly PRIVATE
    -Wl,-z,max-page-size=16384
    -Wl,-z,common-page-size=16384)
