// Desktop input, screenshots and deterministic save/restore probes.
// Usage: CORE ROM OUTPUT_PREFIX [port/key+key/held/idle | save:path | load:path]...
#include <stdio.h>
#include <stdlib.h>
#include <stdbool.h>
#include <stdint.h>
#include <string.h>
#include <dlfcn.h>
#include "libretro.h"
static unsigned width,height,format,frames; static uint16_t buttons[4];
static uint8_t rgb[4096*4096*3]; static uint64_t audioNonzero,audioSamples;
static struct retro_memory_descriptor maps[32];
static unsigned mapCount;
static struct { char *key, *value; } options[512]; static unsigned optionCount;
static bool env(unsigned cmd,void *data){
 if(cmd==RETRO_ENVIRONMENT_SET_PIXEL_FORMAT){format=*(unsigned*)data;return true;}
 if(cmd==RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY||cmd==RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY){*(const char**)data=".";return true;}
 if(cmd==RETRO_ENVIRONMENT_SET_VARIABLES){const struct retro_variable*v=data;for(;v&&v->key&&optionCount<512;v++){const char*p=strstr(v->value,"; ");if(!p)continue;p+=2;options[optionCount].key=strdup(v->key);options[optionCount].value=strndup(p,strcspn(p,"|"));optionCount++;}return true;}
 if(cmd==RETRO_ENVIRONMENT_GET_VARIABLE){struct retro_variable*v=data;const char*override=getenv(v->key);if(override){v->value=override;return true;}for(unsigned i=0;i<optionCount;i++)if(!strcmp(v->key,options[i].key)){v->value=options[i].value;return true;}v->value=NULL;return false;}
 if(cmd==RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE){*(bool*)data=false;return true;}
 if(cmd==RETRO_ENVIRONMENT_GET_CAN_DUPE){*(bool*)data=true;return true;}
 if(cmd==RETRO_ENVIRONMENT_SET_MEMORY_MAPS){const struct retro_memory_map*m; m=data;mapCount=m->num_descriptors; if(mapCount>32)mapCount=32;memcpy(maps,m->descriptors,mapCount*sizeof(maps[0]));return true;}
 return false;
}
static void video(const void *data,unsigned w,unsigned h,size_t pitch){
 frames++; if(!data)return; if(w>4096||h>4096){fprintf(stderr,"invalid video dimensions\n");exit(4);}width=w;height=h;
 for(unsigned y=0;y<h;y++)for(unsigned x=0;x<w;x++){
  unsigned r,g,b; const uint8_t *row=(const uint8_t*)data+y*pitch;
  if(format==RETRO_PIXEL_FORMAT_XRGB8888){uint32_t v=((uint32_t*)row)[x];r=(v>>16)&255;g=(v>>8)&255;b=v&255;}
  else {uint16_t v=((uint16_t*)row)[x];r=((v>>(format==RETRO_PIXEL_FORMAT_RGB565?11:10))&31)*255/31;g=((v>>5)&(format==RETRO_PIXEL_FORMAT_RGB565?63:31))*255/(format==RETRO_PIXEL_FORMAT_RGB565?63:31);b=(v&31)*255/31;}
  size_t o=(y*w+x)*3;rgb[o]=r;rgb[o+1]=g;rgb[o+2]=b;
 }
}
static void sample(int16_t l,int16_t r){audioSamples+=2;audioNonzero+=(l!=0)+(r!=0);}
static size_t audio(const int16_t *data,size_t n){for(size_t i=0;i<n*2;i++){audioSamples++;audioNonzero+=(data[i]!=0);}return n;}
static void poll(void){}
static int16_t input(unsigned p,unsigned device,unsigned idx,unsigned id){(void)device;(void)idx;return p<4&&id<16?!!(buttons[p]&(1u<<id)):0;}
static const uint8_t *busPointer(unsigned addr,unsigned len){
 for(unsigned i=0;i<mapCount;i++){if(!maps[i].ptr)continue;if(maps[i].select && (addr&maps[i].select)!=(maps[i].start&maps[i].select))continue;size_t pos=(addr&~maps[i].disconnect);if(pos<maps[i].start)continue;pos-=maps[i].start;if(pos+len<=maps[i].len)return (const uint8_t*)maps[i].ptr+maps[i].offset+pos;}return NULL;
}
static void *readFile(const char *path,size_t *n){FILE *f=fopen(path,"rb");if(!f){perror(path);exit(5);}fseek(f,0,SEEK_END);*n=ftell(f);rewind(f);void *p=malloc(*n);if(fread(p,1,*n,f)!=*n)exit(6);fclose(f);return p;}
#define FN(ret,name,args) ret (*name)args=dlsym(core,#name)
int main(int argc,char **argv){
 if(argc<4)return 2;void *core=dlopen(argv[1],RTLD_NOW);if(!core){fputs(dlerror(),stderr);return 3;}
 FN(void,retro_set_environment,(retro_environment_t));FN(void,retro_set_video_refresh,(retro_video_refresh_t));FN(void,retro_set_audio_sample,(retro_audio_sample_t));FN(void,retro_set_audio_sample_batch,(retro_audio_sample_batch_t));FN(void,retro_set_input_poll,(retro_input_poll_t));FN(void,retro_set_input_state,(retro_input_state_t));FN(void,retro_init,(void));FN(bool,retro_load_game,(const struct retro_game_info*));FN(void,retro_run,(void));FN(void,retro_set_controller_port_device,(unsigned,unsigned));FN(size_t,retro_serialize_size,(void));FN(bool,retro_serialize,(void*,size_t));FN(bool,retro_unserialize,(const void*,size_t));FN(void*,retro_get_memory_data,(unsigned));FN(size_t,retro_get_memory_size,(unsigned));FN(void,retro_unload_game,(void));FN(void,retro_deinit,(void));
 retro_set_environment(env);retro_set_video_refresh(video);retro_set_audio_sample(sample);retro_set_audio_sample_batch(audio);retro_set_input_poll(poll);retro_set_input_state(input);retro_init();
 size_t n;void *rom=readFile(argv[2],&n);struct retro_game_info game={argv[2],rom,n,NULL};if(!retro_load_game(&game))return 7;
 for(unsigned i=0;i<4;i++)retro_set_controller_port_device(i,i<2?RETRO_DEVICE_JOYPAD:RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD,1));
 if(getenv("QA_FOUR_SCORE")){for(unsigned port=0;port<4;port++)retro_set_controller_port_device(port,port<2?RETRO_DEVICE_JOYPAD:RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD,1));}
 for(int a=4;a<argc;a++){
  if(!strcmp(argv[a],"core-diagnostics")){int*s=dlsym(core,"FSettings");if(s)printf("{\"nesAudio\":[%d,%d,%d,%d,%d,%d,%d]}\n",s[0],s[1],s[2],s[3],s[4],s[5],s[6]);continue;}
  if(!strcmp(argv[a],"firered-position")){const uint8_t*p=busPointer(0x03005008,4);if(!p)return 18;unsigned addr=p[0]|p[1]<<8|p[2]<<16|p[3]<<24;const uint8_t*b=busPointer(addr,6);if(!b)return 18;printf("{\"saveBlock1Address\":%u,\"x\":%d,\"y\":%d,\"mapGroup\":%u,\"mapId\":%u}\n",addr,(int16_t)(b[0]|b[1]<<8),(int16_t)(b[2]|b[3]<<8),b[4],b[5]);continue;}
  if(!strncmp(argv[a],"bus-read:",9)){unsigned addr,len;bool found=false;if(sscanf(argv[a]+9,"%x:%u",&addr,&len)!=2||len>4096)return 18;for(unsigned i=0;i<mapCount;i++){if(!maps[i].ptr)continue;size_t pos;pos=(addr&~maps[i].disconnect);if(pos<maps[i].start)continue;pos-=maps[i].start;if(pos+len>maps[i].len)continue;printf("{\"busAddress\":%u,\"hex\":\"",addr);for(unsigned j=0;j<len;j++)printf("%02x",((uint8_t*)maps[i].ptr)[maps[i].offset+pos+j]);puts("\"}");found=true;}if(!found)return 18;continue;}
  if(!strncmp(argv[a],"ram-save:",9)){size_t z=retro_get_memory_size(RETRO_MEMORY_SYSTEM_RAM);void*s=retro_get_memory_data(RETRO_MEMORY_SYSTEM_RAM);if(!z||!s)return 17;FILE*f=fopen(argv[a]+9,"wb");if(!f)return 14;fwrite(s,1,z,f);fclose(f);continue;}
  if(!strncmp(argv[a],"ram-read:",9)){unsigned off,len;if(sscanf(argv[a]+9,"%x:%u",&off,&len)!=2)return 16;size_t z=retro_get_memory_size(RETRO_MEMORY_SYSTEM_RAM);uint8_t*s=retro_get_memory_data(RETRO_MEMORY_SYSTEM_RAM);if(!s||off+len>z)return 17;printf("{\"ramOffset\":%u,\"hex\":\"",off);for(unsigned i=0;i<len;i++)printf("%02x",s[off+i]);puts("\"}");continue;}
  if(!strncmp(argv[a],"battery-save:",13)){size_t z=retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);void*s=retro_get_memory_data(RETRO_MEMORY_SAVE_RAM);if(!z||!s)return 13;FILE*f=fopen(argv[a]+13,"wb");if(!f)return 14;fwrite(s,1,z,f);fclose(f);continue;}
  if(!strncmp(argv[a],"battery-load:",13)){size_t z;void*s=readFile(argv[a]+13,&z);if(z!=retro_get_memory_size(RETRO_MEMORY_SAVE_RAM))return 15;memcpy(retro_get_memory_data(RETRO_MEMORY_SAVE_RAM),s,z);free(s);continue;}
  if(!strncmp(argv[a],"save:",5)){size_t z=retro_serialize_size();void*s=malloc(z);if(!retro_serialize(s,z))return 8;FILE*f=fopen(argv[a]+5,"wb");if(!f)return 9;fwrite(s,1,z,f);fclose(f);free(s);continue;}
  if(!strncmp(argv[a],"load:",5)){size_t z;void*s=readFile(argv[a]+5,&z);if(!retro_unserialize(s,z))return 10;free(s);if(getenv("QA_FOUR_SCORE")){retro_set_controller_port_device(2,RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD,1));retro_set_controller_port_device(3,RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD,1));}continue;}
  if(!strcmp(argv[a],"verify-state")){
   size_t z=retro_serialize_size();void*s=malloc(z);if(!z||!retro_serialize(s,z))return 8;
   memset(buttons,0,sizeof(buttons));for(unsigned i=0;i<30;i++)retro_run();
   uint64_t first=1469598103934665603ull;for(size_t i=0;i<(size_t)width*height*3;i++)first=(first^rgb[i])*1099511628211ull;
   if(!retro_unserialize(s,z))return 10;for(unsigned i=0;i<30;i++)retro_run();
   uint64_t second=1469598103934665603ull;for(size_t i=0;i<(size_t)width*height*3;i++)second=(second^rgb[i])*1099511628211ull;
   if(!retro_unserialize(s,z))return 10;free(s);
   printf("{\"stateProbe\":true,\"bytes\":%zu,\"replayFrames\":30,\"firstImageHash\":\"%016llx\",\"secondImageHash\":\"%016llx\",\"identicalImage\":%s}\n",z,(unsigned long long)first,(unsigned long long)second,first==second?"true":"false");
   if(first!=second)return 16;continue;
  }
  unsigned p,held,idle;char keys[128];memset(buttons,0,sizeof(buttons));
  if(!strncmp(argv[a],"mix:",4)){
   if(sscanf(argv[a]+4,"%127[^/]/%u/%u",keys,&held,&idle)!=3)return 11;
   for(char *s=strtok(keys,"+");s;s=strtok(NULL,"+")){unsigned key;if(sscanf(s,"%u.%u",&p,&key)!=2||p>=4||key>=16)return 11;buttons[p]|=1u<<key;}
  }else{
   if(sscanf(argv[a],"%u/%127[^/]/%u/%u",&p,keys,&held,&idle)!=4||p>=4)return 11;
   for(char *s=strtok(keys,"+");s;s=strtok(NULL,"+"))if(strcmp(s,"-")){int key=atoi(s);if(key<0||key>=16)return 11;buttons[p]|=1u<<key;}
  }
  for(unsigned f=0;f<held;f++)retro_run();memset(buttons,0,sizeof(buttons));for(unsigned f=0;f<idle;f++)retro_run();
  char file[4096];snprintf(file,sizeof(file),"%s-%02d.ppm",argv[3],a-4);FILE*out=fopen(file,"wb");if(!out)return 12;fprintf(out,"P6\n%u %u\n255\n",width,height);fwrite(rgb,3,width*height,out);fclose(out);
  printf("{\"step\":%d,\"frames\":%u,\"width\":%u,\"height\":%u,\"audioNonzero\":%llu,\"audioSamples\":%llu,\"screenshot\":\"%s\"}\n",a-4,frames,width,height,(unsigned long long)audioNonzero,(unsigned long long)audioSamples,file);
 }
 retro_unload_game();retro_deinit();free(rom);return 0;
}
