#include <genesis.h>
#include "traces.h"
#include "resources.h"
#include "constants.h"
#include "camera.h"

void initHUD() {
    VDP_setWindowHPos(TRUE, 28);
    VDP_setWindowVPos(FALSE, 1);

    // PAL_setColor(15, RGB24_TO_VDPCOLOR(0xffffff));
    VDP_setTextPalette(HUD_PALETTE);

    // const u16 hudTileIndex = TILE_USER_INDEX + (97);
    // const u16 bgHudAttr = TILE_ATTR_FULL(LEVEL_PALETTE, FALSE, FALSE, FALSE, hudTileIndex);

    // VDP_fillTileMapRect(WINDOW, bgHudAttr, 0, 0, 40, 1);
}

void initTraceSprites() {
    // Load trace sprite palette into PAL3
    PAL_setPalette(TRACE_PALETTE, trace_sprite.palette->data, DMA);

    // Clear all trace sprites
    for (int i = 0; i < MAX_TRACE_SPRITES; i++) {
        traceSprites[i].sprite = NULL;
        traceSprites[i].active = FALSE;
        traceSprites[i].collected = FALSE;
    }

    traceSpriteCount = 0;

    // Debug: Print collectables map info
    KLog("Trace sprites: Initializing...");
    KLog_U2("Collectables map size: ", collectables_map.w, "x", collectables_map.h);

    // Debug: Check first few tiles
    KLog("Checking first 10 tiles:");
    for (u16 i = 0; i < 10 && i < (collectables_map.w * collectables_map.h); i++) {
        u16 tileValue = collectables_map.tilemap[i];
        KLog_U2("Tile ", i, " value: ", tileValue);
    }

    // Iterate through the collectables map to find collectable positions
    u16 foundCollectables = 0;
    for (u16 y = 0; y < collectables_map.h; y++) {
        for (u16 x = 0; x < collectables_map.w; x++) {
            // Get the tile value at this position
            u16 tileValue = collectables_map.tilemap[y * collectables_map.w + x];

            // If there's a collectable at this position (non-zero tile value)
            if (tileValue != 0 && traceSpriteCount < MAX_TRACE_SPRITES) {
                foundCollectables++;
                // Calculate world position
                Vect2D_s16 worldPos;
                worldPos.x = x * GAME_TILE_SIZE;
                worldPos.y = y * GAME_TILE_SIZE;

                // Store the position but don't create the sprite yet
                traceSprites[traceSpriteCount].sprite = NULL; // Will be created when visible
                traceSprites[traceSpriteCount].position = worldPos;
                traceSprites[traceSpriteCount].active = TRUE;
                traceSprites[traceSpriteCount].collected = FALSE;

                traceSpriteCount++;

                // Debug: Print sprite creation info
                KLog_U2("Registered trace sprite ", traceSpriteCount, " at pos ", worldPos.x);
            }
        }
    }

    // Debug: Print final counts
    KLog_U1("Found collectables: ", foundCollectables);
    KLog_U1("Registered sprites: ", traceSpriteCount);
}

void updateTraceSprites() {
    // Get camera position for culling
    Vect2D_s16 cameraPos;
    cameraPos.x = getCameraX();
    cameraPos.y = getCameraY();
    
    // Screen dimensions for culling (add some margin)
    const s16 screenWidth = 320;
    const s16 screenHeight = 224;
    const s16 margin = 64; // Extra margin around screen edges
    
    // Update only visible sprites
    for (u16 i = 0; i < traceSpriteCount; i++) {
        if (traceSprites[i].active && !traceSprites[i].collected) {
            // Calculate screen position
            s16 screenX = traceSprites[i].position.x - cameraPos.x;
            s16 screenY = traceSprites[i].position.y - cameraPos.y;
            
            // Check if sprite should be visible on screen (with margin)
            bool shouldBeVisible = (screenX >= -margin && screenX <= screenWidth + margin &&
                                   screenY >= -margin && screenY <= screenHeight + margin);
            
            if (shouldBeVisible) {
                // Create sprite if it doesn't exist
                if (traceSprites[i].sprite == NULL) {
                    traceSprites[i].sprite = SPR_addSprite(&trace_sprite, screenX, screenY, 
                                                          TILE_ATTR(TRACE_PALETTE, FALSE, FALSE, FALSE));
                    
                    // Set random animation (0-3)
                    u16 randomAnim = random() % 4;
                    SPR_setAnim(traceSprites[i].sprite, randomAnim);
                } else {
                    // Update sprite position
                    SPR_setPosition(traceSprites[i].sprite, screenX, screenY);
                    SPR_setVisibility(traceSprites[i].sprite, VISIBLE);
                }
                
                // Check collision with player
                if (checkPlayerCollision(traceSprites[i].position)) {
                    collectTraceSprite(i);
                }
            } else {
                // Remove sprite if it exists and is not visible
                if (traceSprites[i].sprite != NULL) {
                    SPR_releaseSprite(traceSprites[i].sprite);
                    traceSprites[i].sprite = NULL;
                }
            }
        }
    }
}

void cleanupTraceSprites() {
    // Clean up all trace sprites
    for (u16 i = 0; i < traceSpriteCount; i++) {
        if (traceSprites[i].sprite != NULL) {
            SPR_releaseSprite(traceSprites[i].sprite);
            traceSprites[i].sprite = NULL;
        }
    }
    
    traceSpriteCount = 0;
}

static bool useScan2 = FALSE;
void collectTraceSprite(u16 index) {
    if (index < traceSpriteCount && traceSprites[index].active && !traceSprites[index].collected) {
        XGM_startPlayPCM(useScan2 ? SOUND_SCAN_2 : SOUND_SCAN_1, 15, SOUND_PCM_CH1);
        useScan2 = !useScan2;
        traceSprites[index].collected = TRUE;
        if (traceSprites[index].sprite != NULL) {
            SPR_releaseSprite(traceSprites[index].sprite);
            traceSprites[index].sprite = NULL;
        }
        
        // Increase score
        traceScore++;
        
        // Debug: Print collection info
        KLog_U1("Trace collected! Score: ", traceScore);
    }
}

bool checkPlayerCollision(Vect2D_s16 tracePosition) {
    // Get player position and bounds
    extern struct pBody playerBody;
    
    // Get player center position
    s16 playerX = playerBody.globalPosition.x + playerBody.centerOffset.x;
    s16 playerY = playerBody.globalPosition.y + playerBody.centerOffset.y;
    
    // Calculate trace center position (trace is 16x16, so center is +8,+8)
    s16 traceCenterX = tracePosition.x + 8;
    s16 traceCenterY = tracePosition.y + 8;
    
    // Calculate distance between centers
    s16 distanceX = abs(playerX - traceCenterX);
    s16 distanceY = abs(playerY - traceCenterY);
    
    // Collision if within 20 pixels (increased from 16 for better feel)
    return (distanceX < 20 && distanceY < 20);
}

void drawTraceScore() {
    // TODO: get white color from palette
    // u16 color = PAL_getColor(15);
    // PAL_setColor(15, RGB24_TO_VDPCOLOR(0xffffff));
    VDP_drawTextBG(WINDOW, "TRACES:", 1, 0);
    char scoreStr[10];
    sprintf(scoreStr, "%d", traceScore);
    VDP_drawTextBG(WINDOW, scoreStr, 9, 0);
    // PAL_setColor(15, color);
}
