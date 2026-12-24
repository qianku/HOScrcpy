/*
 * hdc 输入指令异步代理（编译版，单次开销 ~0.3ms）
 *
 * 命中 `shell uinput -M|-T|-K ...` 时只把指令追加进队列文件就退出，调用方（Swing EDT）
 * 不再等待 hdc 往返；实际下发由常驻 worker 按 FIFO 串行完成。其它参数原样 execv 真 hdc。
 */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <fcntl.h>
#include <signal.h>

#define MAXT   512
#define MAXPRE 2048
#define MAXPL  2048

static void sanitize(char *s)
{
    for (; *s; s++)
        if (*s == '\t' || *s == '\n' || *s == '\r') *s = ' ';
}

int main(int argc, char **argv)
{
    const char *real  = getenv("HOSCRCPY_REAL_HDC");
    const char *qdir  = getenv("HOSCRCPY_QUEUE_DIR");
    const char *allow = getenv("HOSCRCPY_ASYNC_UINPUT");
    const char *worker = getenv("HOSCRCPY_WORKER");
    char file[4096];
    char pre[MAXPRE], payload[MAXPL], tok[MAXT];
    int i, shell_at = -1;

    if (allow == NULL || allow[0] == '\0') allow = "-M -T -K";

    if (real != NULL && real[0] != '\0' && qdir != NULL && qdir[0] != '\0') {
        for (i = 1; i < argc; i++)
            if (strcmp(argv[i], "shell") == 0) shell_at = i;

        /* shell 可能是第一个子命令（hdc shell uinput ...），此时前置参数为空 */
        if (shell_at >= 1 && shell_at + 1 <= argc - 1) {
            payload[0] = '\0';
            for (i = shell_at + 1; i < argc; i++) {
                snprintf(tok, sizeof tok, "%s", argv[i]);
                sanitize(tok);
                if (i > shell_at + 1) strlcat(payload, " ", sizeof payload);
                strlcat(payload, tok, sizeof payload);
            }
            if (strncmp(payload, "uinput", 6) == 0) {
                const char *sub = payload + 6;
                while (*sub == ' ') sub++;
                if (sub[0] == '-' && (sub[1] == 'M' || sub[1] == 'T' || sub[1] == 'K')) {
                    char want[4];
                    want[0] = '-'; want[1] = sub[1]; want[2] = '\0';
                    if (strstr(allow, want) != NULL) {
                        pre[0] = '\0';
                        for (i = 1; i < shell_at; i++) {
                            snprintf(tok, sizeof tok, "%s", argv[i]);
                            sanitize(tok);
                            if (i > 1) strlcat(pre, "\t", sizeof pre);
                            strlcat(pre, tok, sizeof pre);
                        }
                        if (strlen(pre) + strlen(payload) + 2 < sizeof file) {
                            int fd;
                            snprintf(file, sizeof file, "%s/queue", qdir);
                            fd = open(file, O_WRONLY | O_APPEND | O_CREAT | O_CLOEXEC, 0600);
                            if (fd >= 0) {
                                char line[MAXPRE + MAXPL + 4];
                                int n = snprintf(line, sizeof line, "%s|%s\n", pre, payload);
                                if (n > 0) { ssize_t w = write(fd, line, (size_t)n); (void)w; }
                                close(fd);
                            }
                            /* worker 掉了就地拉起常驻 worker（锚点用启动器 pid，随应用一起收） */
                            {
                                char wp[4200], pidbuf[24]; FILE *pf; long wpidv = 0;
                                const char *anch = getenv("HOSCRCPY_ANCHOR");
                                long anchor = (anch != NULL && anch[0] != '\0') ? atol(anch) : 0;
                                snprintf(wp, sizeof wp, "%s/wpid", qdir);
                                pf = fopen(wp, "r");
                                if (pf != NULL) {
                                    if (fgets(pidbuf, sizeof pidbuf, pf) != NULL) wpidv = atol(pidbuf);
                                    fclose(pf);
                                }
                                if (wpidv > 0 && kill((pid_t)wpidv, 0) != 0) wpidv = 0;
                                if (worker != NULL && worker[0] != '\0' && wpidv == 0) {
                                    char anchbuf[24];
                                    char *wv[3];
                                    pid_t p;
                                    snprintf(anchbuf, sizeof anchbuf, "%ld",
                                             anchor > 0 ? anchor : (long)getppid());
                                    wv[0] = (char *)worker; wv[1] = anchbuf; wv[2] = NULL;
                                    p = fork();
                                    if (p == 0) {
                                        int d = open("/dev/null", O_WRONLY);
                                        if (d >= 0) { dup2(d, 1); dup2(d, 2); close(d); }
                                        setsid();
                                        execv(worker, wv);
                                        _exit(127);
                                    }
                                }
                            }
                            return 0;
                        }
                    }
                }
            }
        }
    }

    if (real == NULL || real[0] == '\0') {
        fprintf(stderr, "hdc-shim: HOSCRCPY_REAL_HDC missing\n");
        return 127;
    }
    {
        char *wargv[argc + 1];
        for (i = 0; i < argc; i++) wargv[i] = argv[i];
        wargv[argc] = NULL;
        execv(real, wargv);
        perror("hdc-shim: execv failed");
        return 127;
    }
}
