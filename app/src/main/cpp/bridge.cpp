#include <jni.h>
#include <cstdio>
#include <cstring>
#include <string>
#include "rime_api.h"

// All calls are serialized by the process-wide decoder worker.
static RimeApi* api;
static RimeSessionId sid;
static bool start(const char* root) {
    if (api) return sid != 0;
    api = rime_get_api();
    static std::string path(root);
    static const char* modules[] = {"default", "grammar", "octagram", nullptr};
    RIME_STRUCT(RimeTraits, t);
    t.shared_data_dir = t.prebuilt_data_dir = t.staging_dir = t.user_data_dir = path.c_str();
    t.app_name = "rime.noshare";
    t.modules = modules;
    t.log_dir = "";
    t.min_log_level = 3;
    api->setup(&t);
    api->initialize(&t);
    if (!api->find_module("octagram") || !api->find_module("grammar")) return false;
    auto s = api->create_session();
    char name[80] = {};
    if (!s || !api->get_current_schema(s, name, sizeof(name)) || strcmp(name, "wanxiang_pure")) return false;
    sid = s;
    return true;
}

static std::string decode(const char* code) {
    std::string result;
    if (!sid || !*code || strlen(code)>48 || strspn(code,"abcdefghijklmnopqrstuvwxyz")!=strlen(code)) return result;
    api->clear_composition(sid);
    api->set_input(sid,code);
    int partial = 0;
    for (size_t i=0; i<16 && partial<3; ++i) {
        if (i && !api->highlight_candidate(sid,i)) break;
        RIME_STRUCT(RimeContext, ctx);
        if (!api->get_context(sid,&ctx)) break;
        auto& m = ctx.menu;
        int k = m.highlighted_candidate_index;
        bool more = !m.is_last_page || k+1<m.num_candidates;
        if (k>=0 && k<m.num_candidates && m.page_no*m.page_size+k==static_cast<int>(i)) {
            auto text = m.candidates[k].text;
            // Exclude partial choices that leave an unconsumed suffix.
            if (text && ctx.commit_text_preview && !strcmp(text,ctx.commit_text_preview)) {
                result += text;
                result += '\n';
                partial = 0;
            } else ++partial;
#ifdef PROBE
            if (i<3) printf(" [%s|%s]",text,ctx.commit_text_preview);
#endif
        }
        api->free_context(&ctx);
        if (!more) break;
    }
    api->clear_composition(sid);
    return result;
}

#ifdef PROBE
int main(int argc, char** argv) {
    if (argc < 3 || !start(argv[1])) return 2;
    for(int i=2;i<argc;i++){
        printf("%s",argv[i]);
        auto r=decode(argv[i]);
        printf(" => %s\n",r.substr(0,r.find('\n')).c_str());
    }
    api->destroy_session(sid);
    api->finalize();
}
#else
extern "C" JNIEXPORT jboolean JNICALL
Java_com_noshare_keyboard_NativeRime_open(JNIEnv* env,jobject,jstring dir) {
    const char* path=env->GetStringUTFChars(dir,nullptr);
    if(!path) return false;
    bool ok=start(path);
    env->ReleaseStringUTFChars(dir,path);
    return ok;
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_noshare_keyboard_NativeRime_query(JNIEnv* env,jobject,jstring input) {
    const char* code=env->GetStringUTFChars(input,nullptr);
    if(!code) return nullptr;
    auto result=decode(code);
    env->ReleaseStringUTFChars(input,code);
    auto bytes=env->NewByteArray(result.size());
    if(bytes) env->SetByteArrayRegion(bytes,0,result.size(),reinterpret_cast<const jbyte*>(result.data()));
    return bytes;
}
#endif
