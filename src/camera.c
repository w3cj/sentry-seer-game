#include "camera.h"

#include "global.h"
#include "constants.h"

#include "resources.h"

Vect2D_s16 cameraPosition;

AABB cameraDeadzone;

// Background scroll position for constant vertical scrolling
static s16 backgroundScrollY = 0;
static u8 frameCounter = 0;
static bool playerAtTop = false;

void setupCamera(Vect2D_u16 deadZoneCenter, u16 deadZoneWidth, u16 deadZoneHeight) {
	//Calculates the bounds of the deadZone
	cameraDeadzone.min.x = deadZoneCenter.x - (deadZoneWidth >> 1);
	cameraDeadzone.max.x = deadZoneCenter.x + (deadZoneWidth >> 1);
	cameraDeadzone.min.y = deadZoneCenter.y - (deadZoneHeight >> 1);
	cameraDeadzone.max.y = deadZoneCenter.y + (deadZoneHeight >> 1);

	//Initialize camera position to center on player starting position
	extern const Vect2D_s16 levelStartPos;
	cameraPosition.x = levelStartPos.x - (SCREEN_WIDTH >> 1);
	cameraPosition.y = levelStartPos.y - (SCREEN_HEIGHT >> 1);

	updateCamera();

	//We force to update the whole layer in order to prevent wrong tile being loaded depending on the position
	MAP_scrollToEx(bga, cameraPosition.x, cameraPosition.y, TRUE);
	// Initialize background with constant vertical scrolling and horizontal parallax
	MAP_scrollToEx(bgb, playerAtTop ? 320 : 0, backgroundScrollY, TRUE);
}

void updateCamera() {
	// Check if player has reached the top of the level (top 25% of level height)
	playerAtTop = playerAtTop || ((playerBody.globalPosition.y + playerBody.centerOffset.y) < 48 && playerBody.globalPosition.x + playerBody.centerOffset.x >= 320);
	
	//Update camera horizontally only if player is at the top of the level
	if (playerAtTop) {
		s16 min = 320;
		if (playerBody.globalPosition.x + playerBody.centerOffset.x > cameraPosition.x + cameraDeadzone.max.x) {
			cameraPosition.x = playerBody.globalPosition.x + playerBody.centerOffset.x - cameraDeadzone.max.x;
		}else if (playerBody.globalPosition.x + playerBody.centerOffset.x < cameraPosition.x + cameraDeadzone.min.x) {
			cameraPosition.x = playerBody.globalPosition.x + playerBody.centerOffset.x - cameraDeadzone.min.x;
		}
		if (cameraPosition.x < min) {
			cameraPosition.x = min;
		}
		VDP_setWindowHPos(TRUE, 28);
    VDP_setWindowVPos(FALSE, 9);
    VDP_drawTextBG(WINDOW, "This is where you'd go", 3, 5);
    VDP_drawTextBG(WINDOW, "through several other levels...", 3, 6);
    VDP_drawTextBG(WINDOW, "and also battle a boss!", 3, 7);
    VDP_drawTextBG(WINDOW, "but I ran out of time... :(", 3, 8);
	} else {
		VDP_setWindowHPos(TRUE, 28);
    VDP_setWindowVPos(FALSE, 1);
		cameraPosition.x = 0;
	}

	if (playerBody.globalPosition.y + playerBody.centerOffset.y > cameraPosition.y + cameraDeadzone.max.y) {
		cameraPosition.y = playerBody.globalPosition.y + playerBody.centerOffset.y - cameraDeadzone.max.y;

	}else if (playerBody.globalPosition.y + playerBody.centerOffset.y < cameraPosition.y + cameraDeadzone.min.y) {
		cameraPosition.y = playerBody.globalPosition.y + playerBody.centerOffset.y - cameraDeadzone.min.y;
	}

	//Clamp camera to the limits of the level
	cameraPosition.x = clamp(cameraPosition.x, 0, CAMERA_MAX_X);
	cameraPosition.y = clamp(cameraPosition.y, 0, CAMERA_MAX_Y);

	// Update background scroll position for constant vertical movement (scroll down every other frame)
	frameCounter++;
	if (frameCounter % 2 == 0) {
		backgroundScrollY += 1;
	}
	
	//Finally we update the position of the camera
	MAP_scrollTo(bga, cameraPosition.x, cameraPosition.y);
	// Update background layer with horizontal parallax and constant vertical scrolling
	MAP_scrollTo(bgb, playerAtTop ? 320 : 0, backgroundScrollY);
}

// Getter functions for camera position
s16 getCameraX() {
	return cameraPosition.x;
}

s16 getCameraY() {
	return cameraPosition.y;
}