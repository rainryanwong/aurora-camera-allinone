// Detached supervisor launcher with an error channel until exec.
#include <cerrno>
#include <csignal>
#include <cstdio>
#include <cstring>
#include <fcntl.h>
#include <string>
#include <sys/file.h>
#include <sys/stat.h>
#include <sys/wait.h>
#include <unistd.h>

struct StartupError { const char* stage; int error; };

static void launchError(int fd, const char* stage) {
    StartupError result{stage, errno};
    auto ignored = write(fd, &result, sizeof(result));
    (void)ignored;
    _exit(1);
}

int main(int argc, char** argv) {
    if (argc != 2 || argv[1][0] != '/') return 2;
    std::string module = argv[1], root = module + "/runtime";
    int startup[2];
    if (pipe2(startup, O_CLOEXEC)) { perror("startup pipe"); return 3; }
    signal(SIGHUP, SIG_IGN);
    pid_t child = fork();
    if (child < 0) { perror("fork"); return 3; }
    if (child > 0) {
        close(startup[1]);
        StartupError result{};
        ssize_t count;
        do { count = read(startup[0], &result, sizeof(result)); } while (count < 0 && errno == EINTR);
        close(startup[0]);
        int status;
        pid_t waited;
        do { waited = waitpid(child, &status, 0); } while (waited < 0 && errno == EINTR);
        if (count == sizeof(result)) {
            fprintf(stderr, "provider service %s: %s\n", result.stage, strerror(result.error));
            return 4;
        }
        return count == 0 && waited == child && WIFEXITED(status) && WEXITSTATUS(status) == 0 ? 0 : 4;
    }

    close(startup[0]);
    if (setsid() < 0) launchError(startup[1], "setsid");
    child = fork();
    if (child < 0) launchError(startup[1], "detach");
    if (child > 0) _exit(0);
    umask(0027);
    if (chdir("/")) launchError(startup[1], "working directory");
    int lock = open((root + "/service.lock").c_str(), O_CREAT | O_RDWR, 0600);
    if (lock < 0 || flock(lock, LOCK_EX | LOCK_NB)) launchError(startup[1], "service lock");
    int log = open((root + "/service.log").c_str(), O_CREAT | O_WRONLY | O_APPEND, 0640);
    int nil = open("/dev/null", O_RDONLY);
    if (log < 0 || nil < 0) launchError(startup[1], "log");
    if (dup2(nil, STDIN_FILENO) < 0 || dup2(log, STDOUT_FILENO) < 0 || dup2(log, STDERR_FILENO) < 0)
        launchError(startup[1], "stdio");
    for (int fd = 3; fd < 1024; ++fd)
        if (fd != lock && fd != startup[1]) close(fd);
    const std::string script = root + "/supervisor.sh";
    execl("/system/bin/sh", "sh", script.c_str(), module.c_str(), static_cast<char*>(nullptr));
    launchError(startup[1], "supervisor exec");
}
