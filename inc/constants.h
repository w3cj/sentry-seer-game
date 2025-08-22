#pragma once

#include <genesis.h>

// Level size constants
#define GAME_TILE_SIZE 16
#define LEVEL_WIDTH_PIXELS 2752
#define LEVEL_HEIGHT_PIXELS 768
#define LEVEL_WIDTH_TILES (LEVEL_WIDTH_PIXELS / GAME_TILE_SIZE)
#define LEVEL_HEIGHT_TILES (LEVEL_HEIGHT_PIXELS / GAME_TILE_SIZE)

// Screen dimensions
#define SCREEN_WIDTH 320
#define SCREEN_HEIGHT 224

// Camera limits (calculated from level size - screen size)
#define CAMERA_MAX_X (LEVEL_WIDTH_PIXELS - SCREEN_WIDTH)
#define CAMERA_MAX_Y (LEVEL_HEIGHT_PIXELS - SCREEN_HEIGHT)
