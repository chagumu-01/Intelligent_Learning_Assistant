/**
 * 扣子 Coze 流式客户端：通过后端代理，不在前端暴露 PAT。
 */
(function (global) {
    'use strict';

    function authHeaders() {
        const headers = { 'Content-Type': 'application/json' };
        const token = localStorage.getItem('auth_token');
        if (token) headers['Authorization'] = 'Bearer ' + token;
        return headers;
    }

    function parseSseChunk(buffer, onEvent) {
        const parts = buffer.split('\n\n');
        const remainder = parts.pop() || '';
        for (const part of parts) {
            const lines = part.split('\n');
            for (const line of lines) {
                if (line.startsWith('data:')) {
                    const json = line.slice(5).trim();
                    if (!json || json === '[DONE]') continue;
                    try {
                        onEvent(JSON.parse(json));
                    } catch (e) {
                        console.warn('SSE parse error', e);
                    }
                }
            }
        }
        return remainder;
    }

    /**
     * 流式调用 Coze 代理
     * @param {Object} payload - 含 module: solve|summary|report|chat
     * @param {Object} callbacks - onDelta, onConversation, onDone, onError
     */
    async function streamChat(payload, callbacks) {
        const res = await fetch('/api/coze/chat/stream', {
            method: 'POST',
            headers: authHeaders(),
            body: JSON.stringify(payload)
        });

        if (res.status === 401) {
            callbacks.onError && callbacks.onError('未登录或登录已过期');
            throw new Error('Unauthorized');
        }
        if (!res.ok) {
            const errText = await res.text();
            callbacks.onError && callbacks.onError('请求失败: ' + res.status + ' ' + errText);
            throw new Error('HTTP ' + res.status);
        }

        const reader = res.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';

        while (true) {
            const { done, value } = await reader.read();
            if (done) break;
            buffer += decoder.decode(value, { stream: true });
            buffer = parseSseChunk(buffer, (event) => {
                if (event.type === 'delta' && event.content) {
                    callbacks.onDelta && callbacks.onDelta(event.content);
                } else if (event.type === 'conversation' && event.conversationId) {
                    callbacks.onConversation && callbacks.onConversation(event.conversationId);
                } else if (event.type === 'done' && event.result) {
                    callbacks.onDone && callbacks.onDone(event.result, event.conversationId);
                } else if (event.type === 'error') {
                    callbacks.onError && callbacks.onError(event.message || '未知错误');
                }
            });
        }
        parseSseChunk(buffer + '\n\n', (event) => {
            if (event.type === 'done' && event.result) {
                callbacks.onDone && callbacks.onDone(event.result);
            } else if (event.type === 'error') {
                callbacks.onError && callbacks.onError(event.message);
            }
        });
    }

    async function fetchConfig() {
        const res = await fetch('/api/coze/config', { headers: authHeaders() });
        if (!res.ok) return { cozeEnabled: false, botId: '' };
        return res.json();
    }

    /** 初始化 Web Chat SDK（仅 bot_id + 后端鉴权） */
    function initWebChatSdk(botId) {
        if (!global.CozeWebSDK || !global.CozeWebSDK.WebChatClient) {
            console.warn('Coze Web SDK 未加载');
            return null;
        }
        return new global.CozeWebSDK.WebChatClient({
            config: { bot_id: botId },
            componentProps: { title: '智能学习助手' },
            auth: {
                type: 'backend',
                backend: { url: window.location.origin + '/api/coze/token' }
            }
        });
    }

    global.CozeClient = {
        streamChat,
        fetchConfig,
        initWebChatSdk
    };
})(window);
