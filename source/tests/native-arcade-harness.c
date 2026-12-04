/* Native ELF smoke and state interoperability. Test-only executable for an isolated Android emulator. */
#include <stdio.h>
#include <stdlib.h>
#include <stdbool.h>
#include <stdint.h>
#include <string.h>
#include <stdarg.h>
#include <dlfcn.h>
#include <sys/stat.h>
#include <unistd.h>
#include "libretro.h"
static const char *system_dir;static char save_dir[128];static unsigned video_frames;static bool dirty;
static char *keys[8192],*values[8192];static unsigned options;
static void logger(enum retro_log_level level,const char *fmt,...){if(level<RETRO_LOG_WARN)return;va_list args;va_start(args,fmt);vfprintf(stderr,fmt,args);va_end(args);}
static bool environment(unsigned command,void *data){
 command &= 0xffff;
 if(command==RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY||command==RETRO_ENVIRONMENT_GET_CONTENT_DIRECTORY){*(const char**)data=system_dir;return true;}
 if(command==RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY){*(const char**)data=save_dir;return true;}
 if(command==RETRO_ENVIRONMENT_GET_LOG_INTERFACE){((struct retro_log_callback*)data)->log=logger;return true;}
 if(command==RETRO_ENVIRONMENT_SET_PIXEL_FORMAT||command==RETRO_ENVIRONMENT_SET_ROTATION||command==RETRO_ENVIRONMENT_SET_GEOMETRY||command==RETRO_ENVIRONMENT_SET_CONTROLLER_INFO)return true;
 if(command==RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE){*(bool*)data=dirty;dirty=false;return true;}
 if(command==RETRO_ENVIRONMENT_SET_VARIABLES){const struct retro_variable *v=data;for(;v->key&&options<8192;v++){const char *p=strchr(v->value,';');if(!p)continue;p++;while(*p==' ')p++;keys[options]=strdup(v->key);values[options]=strndup(p,strcspn(p,"|"));if(strstr(v->key,"neogeo")&&strstr(v->value,"MVS")){free(values[options]);values[options]=strdup("MVS");}options++;}return true;}
 if(command==RETRO_ENVIRONMENT_GET_VARIABLE){struct retro_variable *v=data;for(unsigned i=options;i>0;i--)if(!strcmp(keys[i-1],v->key)){v->value=values[i-1];return true;}v->value=NULL;return false;}
 return false;
}
static void video(const void *data,unsigned w,unsigned h,size_t pitch){if(data&&w&&h)video_frames++;}
static void audio(int16_t a,int16_t b){}
static size_t batch(const int16_t *data,size_t frames){return frames;}
static void poll(void){}
static int16_t input(unsigned p,unsigned d,unsigned i,unsigned b){return 0;}
#define FN(name) __typeof__(name) *f_##name=dlsym(core,#name);if(!f_##name){fprintf(stderr,"missing %s\n",#name);return 3;}
#define NEED(expr) do{if(!(expr)){fprintf(stderr,"FAIL %d: %s\n",__LINE__,#expr);return 4;}}while(0)
int main(int argc,char **argv){
 if(argc!=7){fprintf(stderr,"core rom out-state in-state|- commands|- output.json\n");return 2;}
 char folder[512];snprintf(folder,sizeof(folder),"%s",argv[2]);char *slash=strrchr(folder,'/');NEED(slash);*slash=0;system_dir=folder;snprintf(save_dir,sizeof(save_dir),"/data/local/tmp/arcadeqa/save-%d",getpid());mkdir(save_dir,0700);
 void *core=dlopen(argv[1],RTLD_NOW|RTLD_LOCAL);if(!core){fprintf(stderr,"%s\n",dlerror());return 3;}
 FN(retro_set_environment);FN(retro_set_video_refresh);FN(retro_set_audio_sample);FN(retro_set_audio_sample_batch);FN(retro_set_input_poll);FN(retro_set_input_state);FN(retro_init);FN(retro_load_game);FN(retro_run);FN(retro_serialize_size);FN(retro_serialize);FN(retro_unserialize);FN(retro_unload_game);FN(retro_deinit);
 f_retro_set_environment(environment);f_retro_set_video_refresh(video);f_retro_set_audio_sample(audio);f_retro_set_audio_sample_batch(batch);f_retro_set_input_poll(poll);f_retro_set_input_state(input);f_retro_init();struct retro_game_info game={argv[2],NULL,0,NULL};NEED(f_retro_load_game(&game));
 for(int i=0;i<120;i++)f_retro_run();size_t size=f_retro_serialize_size();NEED(size>0&&size<8*1024*1024);void *state=malloc(size);NEED(state);
 bool restored=false,cheated=false,cleared=false;
 if(strcmp(argv[4],"-")){FILE *in=fopen(argv[4],"rb");NEED(in);NEED(fread(state,1,size,in)==size);NEED(fgetc(in)==EOF);fclose(in);NEED(f_retro_unserialize(state,size));for(int i=0;i<10;i++)f_retro_run();restored=true;}
 if(strcmp(argv[5],"-")){
  FILE *in=fopen(argv[5],"rb");NEED(in);char commands[32769];size_t n=fread(commands,1,32768,in);NEED(!ferror(in)&&fgetc(in)==EOF);fclose(in);commands[n]=0;
  int (*apply)(const char*)=dlsym(core,"retro_arcade_cheats_v1");int (*peek)(unsigned,unsigned)=dlsym(core,"retro_arcade_cheats_peek_v1");int (*once)(const char*)=dlsym(core,"retro_arcade_cheats_once_v1");int (*count)(void)=dlsym(core,"retro_arcade_cheats_count_v1");
  if(!strncmp(commands,"FBNEO:",6)){
   unsigned address=0xffb2e1,value=100;char *suffix=strchr(commands+6,':');if(suffix){*suffix++=0;NEED(sscanf(suffix,"%x:%x",&address,&value)==2);}
   unsigned changed=0;for(unsigned i=0;i<options;i++)if(!strncmp(keys[i],"fbneo-cheat-",12)&&strstr(keys[i],commands+6)){values[i]=strdup("1 - Enabled");changed++;}NEED(changed==1);dirty=true;for(int i=0;i<10;i++)f_retro_run();
   void *(*memory)(unsigned)=dlsym(core,"retro_get_memory_data");size_t (*memory_size)(unsigned)=dlsym(core,"retro_get_memory_size");NEED(memory&&memory_size&&memory_size(RETRO_MEMORY_SYSTEM_RAM)==65536);uint8_t *ram=memory(RETRO_MEMORY_SYSTEM_RAM);NEED(ram&&ram[(address&0xffff)^1]==value);cheated=true;
   for(unsigned i=0;i<options;i++)if(!strncmp(keys[i],"fbneo-cheat-",12)&&strstr(keys[i],commands+6))values[i]=strdup("0 - Disabled");dirty=true;for(int i=0;i<10;i++)f_retro_run();cleared=true;
  }else{
  NEED(apply&&peek&&once&&count);
  unsigned cpu,address,value;NEED(sscanf(commands,"%x:%x:%x",&cpu,&address,&value)==3);NEED(apply(commands)==0);NEED(once(commands)==0);NEED(peek(cpu,address)==(int)value);
  NEED(apply("9:1:1")==-2);NEED(count()>0);for(int i=0;i<10;i++)f_retro_run();cheated=true;NEED(apply("")==0);NEED(count()==0);cleared=true;
  }
 }
 NEED(f_retro_serialize(state,size));FILE *out=fopen(argv[3],"wb");NEED(out);NEED(fwrite(state,1,size,out)==size);fclose(out);free(state);NEED(video_frames>100);
 FILE *result=fopen(argv[6],"wb");NEED(result);fprintf(result,"{\"passed\":true,\"stateBytes\":%zu,\"frames\":%u,\"restored\":%s,\"cheated\":%s,\"cleared\":%s,\"coreOptions\":%u}\n",size,video_frames,restored?"true":"false",cheated?"true":"false",cleared?"true":"false",options);fclose(result);
 f_retro_unload_game();f_retro_deinit();dlclose(core);return 0;
}
