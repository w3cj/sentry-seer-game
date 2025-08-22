#pragma once

#include <genesis.h>

#include "physics.h"
#include "traces.h"

#define SONG_LEVEL_1     65
#define SOUND_SCAN_1       66
#define SOUND_SCAN_2       67
#define SOUND_JUMP       68

#define LEVEL_PALETTE PAL0
#define PLAYER_PALETTE PAL1
#define HUD_PALETTE PAL2
#define TRACE_PALETTE PAL3

#define GROUND_TILE 1
#define LADDER_TILE 2
#define ONE_WAY_PLATFORM_TILE 4

typedef struct {
	u16 joy;
	u16 changed;
	u16 state;
} InputType;

extern InputType input;

extern const fix16 gravityScale;

extern Map* bga;
extern Map* bgb;

// Trace sprites
extern TraceSprite traceSprites[MAX_TRACE_SPRITES];
extern u16 traceSpriteCount;

extern AABB roomSize;
extern AABB playerBounds;

extern u16 VDPTilesFilled;