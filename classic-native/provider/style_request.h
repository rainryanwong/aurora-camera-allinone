// Metadata observation only. Source MIA buffers and original metadata unchanged.
static void style_request(const ImageParams&i,const char*prefix,const char*name,long long ts){
 auto aec=find(i.metadata,"org.quic.camera2.statsconfigs.AECFrameControl"),awb=find(i.metadata,"org.quic.camera2.statsconfigs.AWBFrameControl");
 float lux=0,zoom=zoom_of(i.metadata),mm=0;unsigned cct=0;
 bool params=aec.data&&aec.type==0&&aec.count>=100&&awb.data&&awb.type==0&&awb.count>=16;
 if(params){memcpy(&lux,(const char*)aec.data+96,4);memcpy(&cct,(const char*)awb.data+12,4);}
 auto f=find_tag?find_tag(i.metadata,0x80002):MetadataEntry{};if(f.data&&f.type==2&&f.count==1)memcpy(&mm,f.data,4);
 int mode=integer(find(i.metadata,"xiaomi.app.module")),style=integer(find(i.metadata,"com.xiaomi.sessionparams.stylizationType")),live=integer(find(i.metadata,"com.xiaomi.liveshot.enabled")),render=integer(find(i.metadata,"com.xiaomi.mivi2.renderType")),scene=integer(find(i.metadata,"xiaomi.ai.asd.sceneApplied"));
 bool valid=params&&std::isfinite(lux)&&lux>=0&&lux<=999&&cct>=1&&cct<=10000&&std::isfinite(zoom)&&fabsf(zoom-1)<.001f&&std::isfinite(mm)&&mm>8&&mm<10&&mode==163&&style==1&&live==0&&render==0&&scene==0&&ts>0&&i.width==4096&&i.height==3072&&i.format==35;
 if(!std::isfinite(lux))lux=0;if(!std::isfinite(zoom))zoom=0;if(!std::isfinite(mm))mm=0;
 char path[384];snprintf(path,sizeof(path),"%sstyle-request.json",prefix);FILE*fout=fopen(path,"wx");if(!fout)return;
 bool ok=fprintf(fout,"{\"schema\":1,\"eligible\":%d,\"image_name\":\"%s\",\"timestamp\":%lld,\"width\":%u,\"height\":%u,\"format\":%u,\"AEC\":%.9g,\"CCT\":%u,\"zoom\":%.9g,\"focal\":%.9g,\"module\":%d,\"style\":%d,\"live\":%d,\"render\":%d,\"scene\":%d}\n",valid,name,ts,i.width,i.height,i.format,(double)lux,cct,(double)zoom,(double)mm,mode,style,live,render,scene)>0;
 ok=fclose(fout)==0&&ok;LOG("style request observation image=%s valid=%d saved=%d AEC=%.9g CCT=%u scene=%d",name,valid,ok,(double)lux,cct,scene);
}
