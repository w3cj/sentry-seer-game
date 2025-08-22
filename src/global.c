#include "global.h"

InputType input;

//Global constant that could be used in other files
const fix16 gravityScale = FIX16(0.5);

//Level tilemap
Map* bga;
Map* bgb;

//Trace sprites
TraceSprite traceSprites[MAX_TRACE_SPRITES];
u16 traceSpriteCount;
u16 traceScore = 0;

//Size in pixels of the room
AABB roomSize;
//Player collider bounds position
AABB playerBounds;

//Index of the last tile that has been placed, useful to avoid overlapping
u16 VDPTilesFilled = TILE_USER_INDEX;