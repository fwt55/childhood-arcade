/* Hold the same dlopen handle across games, as an in-process frontend may do. */
#define main one_game_main
#include "native-arcade-harness.c"
#undef main
int main(int argc,char **argv){
 if(argc!=5)return 2;
 void *held=dlopen(argv[1],RTLD_NOW|RTLD_LOCAL);NEED(held);size_t (*size)(void)=dlsym(held,"retro_serialize_size");NEED(size);
 char state[512],receipt[512];snprintf(state,sizeof(state),"%s/switch.state",argv[4]);snprintf(receipt,sizeof(receipt),"%s/switch.json",argv[4]);
 for(int pass=0;pass<4;pass++){
  char *args[]={argv[0],argv[1],argv[2+pass%2],state,"-","-",receipt,NULL};NEED(one_game_main(7,args)==0);
  NEED(size()==0);printf("switch %d completed; unloaded state length zero\n",pass+1);fflush(stdout);
 }
 dlclose(held);return 0;
}
