#pragma once

#include <genesis.h>
#include "resources.h"

// Maximum number of trace sprites that can be active
#define MAX_TRACE_SPRITES 50

// Trace sprite structure
typedef struct {
    Sprite* sprite;
    Vect2D_s16 position;
    bool active;
    bool collected;
} TraceSprite;

// Function declarations
void initTraceSprites();
void updateTraceSprites();
void cleanupTraceSprites();
void collectTraceSprite(u16 index);
bool checkPlayerCollision(Vect2D_s16 tracePosition);
void drawTraceScore();
void initHUD();

// Global variables
extern TraceSprite traceSprites[MAX_TRACE_SPRITES];
extern u16 traceSpriteCount;
extern u16 traceScore;
