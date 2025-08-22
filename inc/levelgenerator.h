#pragma once

#include <genesis.h>

#include "player.h"
#include "global.h"
#include "constants.h"

u16 getTileValue(s16 x, s16 y);

void freeCollisionMap();
void generateCollisionMap(const TileMap* collisionMap);