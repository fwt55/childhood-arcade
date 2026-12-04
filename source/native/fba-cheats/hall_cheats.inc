// Additive FBA2012 CPU-address cheat bridge. No ROM, driver or serialization changes.
// Included after the existing cheat CPU registry in burn/cheat.cpp.
#include <vector>
#include <cstdlib>
#include <cstring>
#include <climits>
#include <cctype>

struct HallArcadeWrite { unsigned cpu; unsigned address; unsigned value; };
static std::vector<HallArcadeWrite> hallArcadeWrites;

static bool HallArcadeCpu(unsigned cpu)
{
    if (cpu >= CHEAT_MAXCPU || cpu >= (unsigned)cheat_core_init_pointer) return false;
    cpu_core_config *c = cpus[cpu].cpuconfig;
    return c && c->active && c->open && c->close && c->read && c->write;
}
static int HallArcadeParse(const char *text, std::vector<HallArcadeWrite>& rows)
{
    if (!text || std::strlen(text) > 32768) return -1;
    while (*text) {
        unsigned long parts[3];
        for (int i=0; i<3; i++) {
            if (!std::isxdigit((unsigned char)*text)) return -1;
            char *end = NULL;
            parts[i] = std::strtoul(text, &end, 16);
            if (end == text || parts[i] > 0xffffffffUL) return -1;
            text = end;
            if (i<2) { if (*text != ':') return -1; text++; }
        }
        if (!HallArcadeCpu((unsigned)parts[0])) return -2;
        if (parts[2] > 255 || rows.size() >= 1024) return -1;
        HallArcadeWrite w={(unsigned)parts[0],(unsigned)parts[1],(unsigned)parts[2]};
        rows.push_back(w);
        if (*text) { if (*text != '\n' && *text != ';') return -1; text++; }
    }
    return 0;
}
static void HallArcadeWriteByte(const HallArcadeWrite& w)
{
    cpu_core_config *c=cpus[w.cpu].cpuconfig;
    INT32 previous=c->active();
    if (previous >= 0) c->close();
    c->open(cpus[w.cpu].nCPU);
    c->write(w.address,w.value);
    c->close();
    if (previous >= 0) c->open(previous);
}
static void HallArcadeCheatApply()
{
    for (size_t i=0; i<hallArcadeWrites.size(); i++) HallArcadeWriteByte(hallArcadeWrites[i]);
}
extern "C" int retro_arcade_cheats_v1(const char *text)
{
    std::vector<HallArcadeWrite> candidate;
    int result=HallArcadeParse(text,candidate);
    if (result) return result; // Invalid requests leave the previous selection intact.
    hallArcadeWrites.swap(candidate);
    return 0;
}
extern "C" int retro_arcade_cheats_once_v1(const char *text)
{
    std::vector<HallArcadeWrite> candidate;
    int result=HallArcadeParse(text,candidate);
    if (result) return result;
    for (size_t i=0; i<candidate.size(); i++) HallArcadeWriteByte(candidate[i]);
    return 0;
}
extern "C" int retro_arcade_cheats_count_v1()
{
    return (int)hallArcadeWrites.size();
}
// Diagnostic byte read for the host regression runner; never used as an address search UI.
extern "C" int retro_arcade_cheats_peek_v1(unsigned cpu,unsigned address)
{
    if (!HallArcadeCpu(cpu)) return -1;
    cpu_core_config *c=cpus[cpu].cpuconfig;
    INT32 previous=c->active();
    if (previous >= 0) c->close();
    c->open(cpus[cpu].nCPU);
    int value=c->read(address);
    c->close();
    if (previous >= 0) c->open(previous);
    return value;
}
