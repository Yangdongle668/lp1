// SPDX-License-Identifier: GPL-3.0-only
#include <jni.h>
#include <stdlib.h>
#include <string.h>
extern char* dispatch(int, int, char*, int);
JNIEXPORT jbyteArray JNICALL Java_io_github_yangdongle668_lp1_Core_call
    (JNIEnv *j, jclass cls, jint op, jint fd, jbyteArray input) {
    int n=(*j)->GetArrayLength(j,input);
    char *p=malloc(n+1);
    if(!p) return NULL;
    (*j)->GetByteArrayRegion(j,input,0,n,(jbyte*)p);
    char *reply=dispatch(op,fd,p,n);
    free(p);
    if(!reply) return NULL;
    int size=strlen(reply);
    jbyteArray a=(*j)->NewByteArray(j,size);
    if(a) (*j)->SetByteArrayRegion(j,a,0,size,(jbyte*)reply);
    free(reply);
    return a;
}
