#include <cerrno>
#include <cstddef>
#include <cstdlib>
#include <cstring>
#include <fcntl.h>
#include <sys/socket.h>
#include <sys/un.h>
#include <unistd.h>

int main(int argc,char** argv){
    if(argc!=3) return 2;
    uid_t uid=strtoul(argv[1],nullptr,10);
    const char* active=argv[2];
    constexpr char name[]="aurora.classic.native";
    sockaddr_un address{};
    address.sun_family=AF_UNIX;
    memcpy(address.sun_path+1,name,sizeof(name)-1);
    unlink(active);
    unsigned retry_ms=100;
    for(;;){
        int fd=socket(AF_UNIX,SOCK_STREAM|SOCK_CLOEXEC,0);
        if(fd<0) return 1;
        if(!connect(fd,reinterpret_cast<sockaddr*>(&address),offsetof(sockaddr_un,sun_path)+sizeof(name))){
            ucred peer{};
            socklen_t length=sizeof(peer);
            char ready;
            if(!getsockopt(fd,SOL_SOCKET,SO_PEERCRED,&peer,&length)&&peer.uid==uid&&read(fd,&ready,1)==1&&ready==1){
                int marker=open(active,O_WRONLY|O_CREAT|O_CLOEXEC,0644);
                if(marker>=0){
                    retry_ms=100;
                    close(marker);
                    while(read(fd,&ready,1)<0&&errno==EINTR){}
                    unlink(active);
                }
            }
        }
        close(fd);
        usleep(retry_ms*1000);
        if(retry_ms<400) retry_ms*=2;
    }
}

