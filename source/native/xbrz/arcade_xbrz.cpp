#include "xbrz.h"
#include <vector>
#include <cstdint>
#include <cstring>
#include <new>
#include <mutex>
#include <condition_variable>
#include <thread>
#include <exception>
#include <algorithm>
static std::mutex arcadeDisplayMutex;
// xBRZ explicitly supports concurrent non-overlapping source-row slices.
class ArcadeScaleWorkers {
 std::mutex m;std::condition_variable wake,finished;std::vector<std::thread> threads;
 bool stopping=false;unsigned generation=0;int pending=0,w=0,h=0;const uint32_t* input=nullptr;uint32_t* output=nullptr;xbrz::ScalerCfg config;std::exception_ptr failure;
 void worker(int index){unsigned observed=0;for(;;){std::unique_lock<std::mutex> lock(m);wake.wait(lock,[&]{return stopping||observed!=generation;});if(stopping)return;observed=generation;auto src=input;auto dst=output;int width=w,height=h,parts=int(threads.size())+1;xbrz::ScalerCfg cfg=config;lock.unlock();std::exception_ptr error;try{xbrz::scale(2,src,dst,width,height,xbrz::ColorFormat::rgb,cfg,index*height/parts,(index+1)*height/parts);}catch(...){error=std::current_exception();}lock.lock();if(error&&!failure)failure=error;if(--pending==0)finished.notify_one();}}
public:
 ArcadeScaleWorkers(){
 #ifndef ARCADE_SINGLE_THREAD_REFERENCE
 unsigned cores=std::thread::hardware_concurrency();int count=cores>=3?2:cores==2?1:0;
 for(int i=1;i<=count;i++)try{threads.emplace_back([this,i]{worker(i);});}catch(...){break;}
 #endif
 }
 ~ArcadeScaleWorkers(){{std::lock_guard<std::mutex> lock(m);stopping=true;}wake.notify_all();for(auto& t:threads)if(t.joinable())t.join();}
 void run(const uint32_t* src,uint32_t* dst,int width,int height,const xbrz::ScalerCfg& cfg){if(threads.empty()){xbrz::scale(2,src,dst,width,height,xbrz::ColorFormat::rgb,cfg);return;}{std::lock_guard<std::mutex> lock(m);input=src;output=dst;w=width;h=height;config=cfg;failure=nullptr;pending=int(threads.size());++generation;}wake.notify_all();std::exception_ptr error;try{xbrz::scale(2,src,dst,width,height,xbrz::ColorFormat::rgb,cfg,0,height/(int(threads.size())+1));}catch(...){error=std::current_exception();}std::unique_lock<std::mutex> lock(m);finished.wait(lock,[&]{return pending==0;});if(error)std::rethrow_exception(error);if(failure)std::rethrow_exception(failure);}
};
extern "C" __attribute__((visibility("default"))) int arcade_xbrz2x(const void* pixels,int width,int height,int pixelBytes,void* output,int capacity){
 if(!pixels||!output||width<1||height<1||width>1024||height>1024||width*height>262144||(pixelBytes!=2&&pixelBytes!=4)||capacity<width*height*16)return 1;
 try{std::lock_guard<std::mutex> guard(arcadeDisplayMutex);thread_local std::vector<uint32_t> source;source.resize(width*height);
 if(pixelBytes==4){const uint32_t* p=static_cast<const uint32_t*>(pixels);for(int i=0;i<width*height;i++)source[i]=p[i]&0x00ffffff;}
 else{const uint16_t* p=static_cast<const uint16_t*>(pixels);for(int i=0;i<width*height;i++){uint16_t v=p[i];uint32_t r=(v>>11)&31,g=(v>>5)&63,b=v&31;source[i]=((r*255/31)<<16)|((g*255/63)<<8)|(b*255/31);}}
 xbrz::ScalerCfg c;c.steepDirectionThreshold=2.2;static ArcadeScaleWorkers workers;workers.run(source.data(),static_cast<uint32_t*>(output),width,height,c);return 0;
 }catch(const std::bad_alloc&){return 2;}catch(...){return 3;}
}
