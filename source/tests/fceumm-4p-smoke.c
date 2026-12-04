#include <stdio.h>
#include <stdlib.h>
#include <stdbool.h>
#include <stdint.h>
#include "/tmp/codex-fceumm-src/src/drivers/libretro/libretro-common/include/libretro.h"
static unsigned long polls[4]; static unsigned frames;
static bool env(unsigned cmd,void *p){if(cmd==RETRO_ENVIRONMENT_SET_PIXEL_FORMAT)return true; if(cmd==RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY || cmd==RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY){*(const char**)p="/tmp";return true;}return false;}
static void vid(const void*d,unsigned w,unsigned h,size_t p){(void)d;(void)w;(void)h;(void)p;frames++;}
static void aud(int16_t l,int16_t r){(void)l;(void)r;}
static size_t audb(const int16_t*d,size_t n){(void)d;return n;}
static void poll(void){}
static int16_t input(unsigned port,unsigned device,unsigned idx,unsigned id){(void)device;(void)idx;(void)id;if(port<4)polls[port]++;return 0;}
int main(int argc,char**argv){if(argc!=2)return 2;FILE*f=fopen(argv[1],"rb");if(!f)return 3;fseek(f,0,SEEK_END);long n=ftell(f);rewind(f);void*b=malloc(n);if(!b)return 4;fread(b,1,n,f);fclose(f);retro_set_environment(env);retro_set_video_refresh(vid);retro_set_audio_sample(aud);retro_set_audio_sample_batch(audb);retro_set_input_poll(poll);retro_set_input_state(input);retro_init();struct retro_game_info game={argv[1],b,(size_t)n,NULL};if(!retro_load_game(&game)){puts("load failed");return 5;}for(unsigned i=0;i<4;i++)retro_set_controller_port_device(i,i<2?RETRO_DEVICE_JOYPAD:RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD,1));for(int i=0;i<600;i++)retro_run();printf("frames=%u polls=%lu,%lu,%lu,%lu\n",frames,polls[0],polls[1],polls[2],polls[3]);retro_unload_game();retro_deinit();free(b);return !(frames>=600&&polls[0]&&polls[1]&&polls[2]&&polls[3]);}
