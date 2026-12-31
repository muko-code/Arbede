// Shared 640 x 480 coordinates. Reserve a fourth line for the chat prompt.
#define ARBEDE_LINES 3
#define ARBEDE_STEP 14
#define ARBEDE_TEXT 11
#define ARBEDE_STATUS(top) ((top) + (ARBEDE_LINES + 1) * ARBEDE_STEP + 6)
#define ARBEDE_CENTER(top) (ARBEDE_STATUS(top) + 6)
