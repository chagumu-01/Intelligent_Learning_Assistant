const { createApp, ref, reactive, computed, watch, nextTick, onMounted } = Vue;

/* Lucide 图标（与 lucide-react 同源，见 lucide-icons.js / npm run build:icons） */
const I = window.LucideIcons || {};

const app = createApp({
    setup() {
        /* ========== Auth State ========== */
        const isLoggedIn = ref(false);
        const authChecking = ref(true);
        const authPage = ref('login');
        const authUsername = ref('');
        const authPassword = ref('');
        const authPasswordConfirm = ref('');
        const authEmail = ref('');
        const authLoading = ref(false);
        const authError = ref('');
        const currentUser = reactive({ id: 0, username: '', email: '' });

        /* ========== State ========== */
        const currentPage = ref('home');
        const sidebarCollapsed = ref(false);
        const greeting = computed(() => {
            const h = new Date().getHours();
            if (h < 6) return '夜深了，注意休息';
            if (h < 9) return '早上好';
            if (h < 12) return '上午好';
            if (h < 14) return '中午好';
            if (h < 18) return '下午好';
            return '晚上好';
        });

        const dailyTip = ref('每天解决5道题，进步看得见。');
        const toast = reactive({ show: false, message: '' });

        /* ========== Confirm Dialog ========== */
        const confirmDialog = reactive({
            show: false,
            title: '',
            message: '',
            confirmText: '确定',
            cancelText: '取消',
            type: 'warning', // 'danger' | 'warning' | 'info'
            resolve: null
        });

        const showConfirm = (message, title = '操作确认', type = 'warning') => {
            return new Promise((resolve) => {
                confirmDialog.resolve = resolve;
                confirmDialog.title = title;
                confirmDialog.message = message;
                confirmDialog.type = type;
                confirmDialog.show = true;
            });
        };

        const handleConfirmOk = () => {
            confirmDialog.show = false;
            if (confirmDialog.resolve) confirmDialog.resolve(true);
        };

        const handleConfirmCancel = () => {
            confirmDialog.show = false;
            if (confirmDialog.resolve) confirmDialog.resolve(false);
        };

        const navItems = [
            { id: 'home', icon: I.home, label: '首页' },
            { id: 'solve', icon: I.brain, label: 'AI解题' },
            { id: 'summary', icon: I.fileText, label: '文本摘要' },
            { id: 'mistakes', icon: I.bookOpen, label: '错题本' },
            { id: 'report', icon: I.chartBar, label: '学习报告' },
            { id: 'profile', icon: I.user, label: '个人中心' }
        ];

        // Dashboard
        const dashboard = reactive({ cards: [], quickActions: [], recentActivity: [], focusTips: [] });
        const health = reactive({ aiEnabled: false, cozeEnabled: false, botId: '' });
        const solveStreaming = ref(false);
        const summaryStreaming = ref(false);
        const reportAiText = ref('');
        const reportAiLoading = ref(false);
        let cozeWebClient = null;

        // Profile
        const profile = reactive({ name: '学习者', grade: '高一', goal: '', targetExamDate: '', bio: '', darkMode: false });
        const profileForm = reactive({ name: '', grade: '', goal: '', targetExamDate: '', bio: '', darkMode: false });
        const fontSizeLevel = ref(3);
        const fontSizeLabels = ['特小', '小', '标准', '大', '特大'];
        const fontSizeLabel = computed(() => fontSizeLabels[fontSizeLevel.value - 1] || '标准');
        const translateEnabled = ref(false);

        // Solve
        const solveInputType = ref('text');
        const solveSubject = ref('数学');
        const solveStyle = ref('标准讲解');
        const solveQuestion = ref('');
        const solveIsCorrect = ref(false);
        const solveAddMistake = ref(true);
        const solving = ref(false);
        const solveResult = ref(null);
        const quickSubject = ref('数学');
        const quickQuestion = ref('');

        // Camera
        const capturedImage = ref(null);
        const fileInput = ref(null);
        const videoPreview = ref(null);
        const canvasPreview = ref(null);

        // Voice
        const isListening = ref(false);
        const voiceText = ref('');
        const voiceSupported = ref(false);
        let recognition = null;

        // Follow-up chat
        const followUpText = ref('');
        const followUpMessages = ref([]);

        // Summary
        const summarySourceType = ref('text');
        const summaryLevel = ref('standard');
        const summaryText = ref('');
        const summarizing = ref(false);
        const summaryResult = ref(null);
        const summaryActiveTab = ref('standard');
        const summaryPdfFileName = ref('');
        const pdfParsing = ref(false);

        // Mistakes
        const mistakes = ref([]);
        const showAddMistake = ref(false);
        const mistakeFilterSubject = ref('');
        const mistakeFilterKeyword = ref('');
        const filteredMistakes = computed(() => {
            return mistakes.value.filter(item => {
                if (mistakeFilterSubject.value && item.subject !== mistakeFilterSubject.value) return false;
                if (mistakeFilterKeyword.value && !(item.knowledgePoint || '').includes(mistakeFilterKeyword.value)
                    && !(item.question || '').includes(mistakeFilterKeyword.value)) return false;
                return true;
            });
        });
        const newMistake = reactive({ subject: '数学', knowledgePoint: '', reason: '概念不清', question: '', analysis: '' });
        const reasonChart = ref(null);
        const topicChart = ref(null);

        // Report
        const report = reactive({ overview: [], weaknesses: [], recommendations: [], masteryMap: [], heatmapData: [] });
        const masteryChart = ref(null);
        const planGoal = ref('');
        const planWeakPoint = ref('');
        const planDays = ref(7);
        const planGenerating = ref(false);
        const currentPlan = ref(null);

        /* ========== Methods ========== */
        const navigate = (page) => {
            currentPage.value = page;
            if (page === 'home') loadDashboard();
            else if (page === 'report') loadReport();
            else if (page === 'mistakes') loadMistakes();
            else if (page === 'profile') loadProfileData();
        };

        const showToast = (msg) => {
            toast.message = msg;
            toast.show = true;
            setTimeout(() => { toast.show = false; }, 2000);
        };

        const api = async (path, options = {}) => {
            try {
                const headers = { 'Content-Type': 'application/json' };
                const token = localStorage.getItem('auth_token');
                if (token) headers['Authorization'] = 'Bearer ' + token;
                const res = await fetch(path, {
                    headers,
                    ...options
                });
                if (res.status === 401) {
                    // Token expired, force logout
                    localStorage.removeItem('auth_token');
                    isLoggedIn.value = false;
                    showToast('登录已过期，请重新登录');
                    throw new Error('Unauthorized');
                }
                if (!res.ok) throw new Error('HTTP ' + res.status);
                return await res.json();
            } catch (e) {
                if (e.message !== 'Unauthorized') {
                    showToast('请求失败: ' + e.message);
                }
                throw e;
            }
        };

        /* --- Auth --- */
        const switchAuth = (page) => {
            authPage.value = page;
            authError.value = '';
            authPassword.value = '';
            authPasswordConfirm.value = '';
        };

        const handleLogin = async () => {
            authError.value = '';
            if (!authUsername.value.trim()) { authError.value = '请输入用户名'; return; }
            if (!authPassword.value) { authError.value = '请输入密码'; return; }
            authLoading.value = true;
            try {
                const res = await fetch('/api/auth/login', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        username: authUsername.value.trim(),
                        password: authPassword.value
                    })
                });
                const data = await res.json();
                if (data.success) {
                    localStorage.setItem('auth_token', data.token);
                    Object.assign(currentUser, data.user);
                    isLoggedIn.value = true;
                    authPassword.value = '';
                    showToast('登录成功，欢迎回来！');
                    loadDashboard();
                    loadProfileData();
                    initVoice();
                    initCozeSdk();
                } else {
                    authError.value = data.message || '登录失败';
                }
            } catch (e) {
                authError.value = '网络错误，请稍后重试';
            } finally {
                authLoading.value = false;
            }
        };

        const handleRegister = async () => {
            authError.value = '';
            if (!authUsername.value.trim() || authUsername.value.trim().length < 2) {
                authError.value = '用户名至少需要2个字符';
                return;
            }
            if (!authPassword.value || authPassword.value.length < 6) {
                authError.value = '密码至少需要6个字符';
                return;
            }
            if (authPassword.value !== authPasswordConfirm.value) {
                authError.value = '两次密码输入不一致';
                return;
            }
            authLoading.value = true;
            try {
                const res = await fetch('/api/auth/register', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        username: authUsername.value.trim(),
                        password: authPassword.value,
                        email: authEmail.value.trim()
                    })
                });
                const data = await res.json();
                if (data.success) {
                    localStorage.setItem('auth_token', data.token);
                    Object.assign(currentUser, data.user);
                    isLoggedIn.value = true;
                    authPassword.value = '';
                    authPasswordConfirm.value = '';
                    authEmail.value = '';
                    showToast('注册成功！');
                    loadDashboard();
                    loadProfileData();
                    initVoice();
                    initCozeSdk();
                } else {
                    authError.value = data.message || '注册失败';
                }
            } catch (e) {
                authError.value = '网络错误，请稍后重试';
            } finally {
                authLoading.value = false;
            }
        };

        const checkAuth = async () => {
            const token = localStorage.getItem('auth_token');
            if (!token) { isLoggedIn.value = false; authChecking.value = false; return; }
            try {
                const res = await fetch('/api/auth/me', {
                    headers: { 'Authorization': 'Bearer ' + token }
                });
                if (res.ok) {
                    const data = await res.json();
                    Object.assign(currentUser, data);
                    isLoggedIn.value = true;
                } else {
                    localStorage.removeItem('auth_token');
                    isLoggedIn.value = false;
                }
            } catch (e) {
                isLoggedIn.value = false;
            } finally {
                authChecking.value = false;
            }
        };

        const handleLogout = async () => {
            const confirmed = await showConfirm('确定要退出登录吗？', '退出确认', 'info');
            if (!confirmed) return;
            const token = localStorage.getItem('auth_token');
            if (token) {
                try {
                    await fetch('/api/auth/logout', {
                        method: 'POST',
                        headers: { 'Authorization': 'Bearer ' + token }
                    });
                } catch (e) { /* silent */ }
            }
            localStorage.removeItem('auth_token');
            isLoggedIn.value = false;
            authPage.value = 'login';
            authUsername.value = '';
            authPassword.value = '';
            authPasswordConfirm.value = '';
            authEmail.value = '';
            showToast('已退出登录');
        };

        /* --- Dashboard --- */
        const loadDashboard = async () => {
            try {
                const data = await api('/api/dashboard');
                Object.assign(dashboard, data);
                dailyTip.value = data.focusTips ? data.focusTips[Math.floor(Math.random() * data.focusTips.length)] : '每天进步一点点。';
            } catch (e) { /* silent */ }
        };

        const getStatIcon = (title) => {
            if (title.includes('时长')) return I.clock;
            if (title.includes('解题')) return I.pen;
            if (title.includes('摘要')) return I.fileText;
            if (title.includes('错题')) return I.bookOpen;
            if (title.includes('报告')) return I.chartBar;
            return I.target;
        };

        const getActionIcon = (act) => {
            if (act.includes('解题')) return I.brain;
            if (act.includes('摘要')) return I.fileText;
            if (act.includes('错题')) return I.bookOpen;
            if (act.includes('报告')) return I.chartBar;
            return I.rocket;
        };

        const getSubjectIcon = (subject) => {
            if (subject === '物理') return I.atom;
            if (subject === '化学') return I.flask;
            return I.math;
        };

        const runCozeStream = (payload, handlers) => {
            if (!window.CozeClient || !health.cozeEnabled) {
                return Promise.reject(new Error('Coze not enabled'));
            }
            return window.CozeClient.streamChat(payload, handlers);
        };

        const mergeSolveResult = (result, streamedAnswer) => {
            if (result && result.error) {
                showToast(result.error);
                if (streamedAnswer) {
                    return {
                        answer: streamedAnswer,
                        knowledgePoint: '',
                        steps: [],
                        pitfalls: [],
                        similarTraining: [],
                        encouragement: '',
                        rawContent: streamedAnswer
                    };
                }
                return null;
            }
            if (result && !result.answer && streamedAnswer) {
                result.answer = streamedAnswer;
            }
            return result;
        };

        const quickSolve = async () => {
            if (!quickQuestion.value.trim()) { showToast('请输入题目'); return; }
            solveSubject.value = quickSubject.value;
            solveQuestion.value = quickQuestion.value;
            currentPage.value = 'solve';
            await handleSolve();
            quickQuestion.value = '';
        };

        /* --- Solve --- */
        const handleSolve = async () => {
            if (!solveQuestion.value.trim()) { showToast('请输入题目内容'); return; }
            solving.value = true;
            solveResult.value = null;
            followUpMessages.value = [];
            const body = {
                subject: solveSubject.value,
                question: solveQuestion.value,
                expectation: solveStyle.value,
                inputType: 'text',
                isCorrect: solveIsCorrect.value,
                addMistake: solveAddMistake.value
            };
            try {
                if (health.cozeEnabled) {
                    solveStreaming.value = true;
                    solveResult.value = {
                        answer: '',
                        knowledgePoint: '',
                        steps: [],
                        pitfalls: [],
                        similarTraining: [],
                        encouragement: ''
                    };
                    let streamed = '';
                    await runCozeStream({ module: 'solve', ...body }, {
                        onDelta: (chunk) => {
                            streamed += chunk;
                            solveResult.value.answer += chunk;
                        },
                        onDone: (result) => {
                            const merged = mergeSolveResult(result, streamed);
                            solveResult.value = merged;
                            solveStreaming.value = false;
                            if (merged && solveAddMistake.value) showToast('已自动加入错题本');
                        },
                        onError: (msg) => {
                            solveStreaming.value = false;
                            if (streamed) {
                                solveResult.value = { answer: streamed, knowledgePoint: '', steps: [], pitfalls: [], similarTraining: [], encouragement: '', rawContent: streamed };
                            } else {
                                solveResult.value = null;
                            }
                            showToast(msg);
                        }
                    });
                } else {
                    solveResult.value = await api('/api/solve', {
                        method: 'POST',
                        body: JSON.stringify(body)
                    });
                    if (solveAddMistake.value) showToast('已自动加入错题本');
                }
            } catch (e) { solveStreaming.value = false; }
            finally { solving.value = false; }
        };

        /* --- Camera --- */
        const startCamera = async () => {
            try {
                const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
                videoPreview.value.style.display = 'block';
                videoPreview.value.srcObject = stream;
                videoPreview.value.play();
                showToast('摄像头已开启，点击拍照按钮');
            } catch (e) {
                showToast('无法访问摄像头: ' + e.message);
            }
        };

        const handleImageUpload = (e) => {
            const file = e.target.files[0];
            if (!file) return;
            const reader = new FileReader();
            reader.onload = (ev) => { capturedImage.value = ev.target.result; };
            reader.readAsDataURL(file);
        };

        const handleImageSolve = async () => {
            if (!capturedImage.value) return;
            solving.value = true;
            try {
                // Extract text from image using a simple approach
                // In production, would use Tesseract.js or backend OCR
                const textResult = await extractTextFromImage(capturedImage.value);
                solveQuestion.value = textResult || '[图片识别结果] 请手动输入题目内容，或切换到文字输入模式。';
                solveInputType.value = 'text';
                showToast('图片已转文字，请确认题目内容后点击解题');
            } catch (e) {
                showToast('图片识别失败，请尝试文字输入');
            } finally { solving.value = false; }
        };

        const extractTextFromImage = async (imageDataUrl) => {
            // Try Tesseract if loaded, otherwise return placeholder
            if (typeof Tesseract !== 'undefined') {
                try {
                    const worker = await Tesseract.createWorker('chi_sim+eng');
                    const { data } = await worker.recognize(imageDataUrl);
                    await worker.terminate();
                    return data.text.trim();
                } catch (e) { /* fallback */ }
            }
            // Fallback: use canvas to create a simple representation
            try {
                const img = new Image();
                img.src = imageDataUrl;
                await new Promise((resolve, reject) => {
                    img.onload = resolve;
                    img.onerror = reject;
                });
                const canvas = document.createElement('canvas');
                canvas.width = img.width;
                canvas.height = img.height;
                const ctx = canvas.getContext('2d');
                ctx.drawImage(img, 0, 0);
                // Simple approach: return message asking user to type
                return '';
            } catch (e) { return ''; }
        };

        /* --- Voice --- */
        const isLocalhost = () => ['localhost', '127.0.0.1', '::1'].includes(window.location.hostname);

        const isVoiceRuntimeSupported = () => {
            const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
            return !!SpeechRecognition && (window.isSecureContext || isLocalhost());
        };

        const voiceMessages = {
            unsupported: '当前浏览器或访问地址不支持语音识别，请使用 Chrome/Edge 并通过 localhost 或 HTTPS 访问',
            startFailed: '无法启动语音识别，请先在浏览器中允许麦克风权限',
            noInput: '请先录音',
            notAllowed: '麦克风权限被拒绝，请在浏览器设置中允许麦克风访问',
            noSpeech: '没有检测到有效语音，请靠近麦克风后重试',
            audioCapture: '未找到可用的麦克风设备',
            network: '语音识别服务连接失败，请检查网络后重试',
            aborted: '语音识别已中止',
            language: '当前浏览器不支持中文语音识别',
            service: '语音识别服务不可用，请使用 Chrome/Edge 并通过 HTTPS 或 localhost 访问',
            grammar: '语音识别配置错误'
        };

        const initVoice = () => {
            if (recognition) return true;
            const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
            if (!SpeechRecognition) {
                voiceSupported.value = false;
                return false;
            }
            voiceSupported.value = window.isSecureContext || isLocalhost();
            recognition = new SpeechRecognition();
            recognition.lang = 'zh-CN';
            recognition.continuous = false;
            recognition.interimResults = true;
            recognition.maxAlternatives = 1;
            recognition.onstart = () => {
                isListening.value = true;
            };
            recognition.onresult = (event) => {
                let transcript = '';
                for (let i = 0; i < event.results.length; i++) {
                    if (event.results[i] && event.results[i][0]) {
                        transcript += event.results[i][0].transcript;
                    }
                }
                voiceText.value = transcript.trim();
            };
            recognition.onerror = (e) => {
                console.error('Speech recognition error:', e.error, e.message);
                isListening.value = false;
                const errorMessages = {
                    'not-allowed': voiceMessages.notAllowed,
                    'no-speech': voiceMessages.noSpeech,
                    'audio-capture': voiceMessages.audioCapture,
                    'network': voiceMessages.network,
                    'aborted': voiceMessages.aborted,
                    'language-not-supported': voiceMessages.language,
                    'service-not-allowed': voiceMessages.service,
                    'bad-grammar': voiceMessages.grammar
                };
                const msg = errorMessages[e.error] || ('语音识别错误: ' + e.error);
                showToast(msg);
            };
            recognition.onend = () => {
                isListening.value = false;
            };
            return true;
        };

        const toggleVoice = async () => {
            if (!isVoiceRuntimeSupported() || !initVoice()) {
                voiceSupported.value = false;
                showToast(voiceMessages.unsupported);
                return;
            }
            if (isListening.value) {
                try { recognition.stop(); } catch (e) { /* ignore */ }
                isListening.value = false;
                return;
            }
            voiceText.value = '';
            // 先同步获取麦克风权限，再启动语音识别（避免两个请求冲突）
            try {
                if (navigator.mediaDevices && navigator.mediaDevices.getUserMedia) {
                    const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
                    stream.getTracks().forEach(track => track.stop());
                }
            } catch (permErr) {
                console.error('Microphone permission denied:', permErr);
                showToast(voiceMessages.notAllowed);
                return;
            }
            // 权限已拿到，安全启动识别
            try {
                recognition.start();
            } catch (e) {
                console.error('Failed to start speech recognition:', e);
                isListening.value = false;
                showToast(voiceMessages.startFailed);
            }
        };

        const handleVoiceSolve = async () => {
            if (!voiceText.value.trim()) { showToast(voiceMessages.noInput); return; }
            solveQuestion.value = voiceText.value;
            await handleSolve();
        };

        /* --- Follow-up Chat --- */
        const sendFollowUp = async () => {
            const text = followUpText.value.trim();
            if (!text) return;
            followUpMessages.value.push({ id: Date.now(), role: 'user', content: text });
            followUpText.value = '';
            const assistantId = Date.now() + 1;
            try {
                if (health.cozeEnabled) {
                    const assistantMsg = { id: assistantId, role: 'assistant', content: '', streaming: true };
                    followUpMessages.value.push(assistantMsg);
                    await runCozeStream({ module: 'solve', message: text, followUp: true }, {
                        onDelta: (chunk) => {
                            assistantMsg.content += chunk;
                        },
                        onDone: (result) => {
                            assistantMsg.content = result.reply || assistantMsg.content;
                            assistantMsg.streaming = false;
                        },
                        onError: (msg) => {
                            assistantMsg.streaming = false;
                            assistantMsg.content = msg;
                        }
                    });
                } else {
                    const data = await api('/api/chat', {
                        method: 'POST',
                        body: JSON.stringify({ message: text })
                    });
                    followUpMessages.value.push({ id: assistantId, role: 'assistant', content: data.reply });
                }
            } catch (e) { /* error handled */ }
        };

        /* --- Summary --- */
        const handlePdfUpload = async (e) => {
            const file = e.target.files[0];
            if (!file) return;
            if (file.type !== 'application/pdf' && !file.name.toLowerCase().endsWith('.pdf')) {
                showToast('请选择PDF文件');
                return;
            }
            summaryPdfFileName.value = file.name;
            pdfParsing.value = true;
            summaryText.value = '';
            try {
                // 设置 PDF.js worker
                if (typeof pdfjsLib !== 'undefined') {
                    pdfjsLib.GlobalWorkerOptions.workerSrc = 'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.worker.min.js';
                }
                const arrayBuffer = await file.arrayBuffer();
                const pdfDoc = await (typeof pdfjsLib !== 'undefined'
                    ? pdfjsLib.getDocument({ data: arrayBuffer }).promise
                    : window.pdfjsLib.getDocument({ data: arrayBuffer }).promise);
                let fullText = '';
                for (let i = 1; i <= pdfDoc.numPages; i++) {
                    const page = await pdfDoc.getPage(i);
                    const textContent = await page.getTextContent();
                    const pageText = textContent.items.map(item => item.str).join(' ');
                    fullText += pageText + '\n';
                }
                summaryText.value = fullText.trim();
                showToast(`PDF解析成功，共${pdfDoc.numPages}页，已提取文本`);
            } catch (err) {
                console.error('PDF解析失败:', err);
                summaryText.value = '';
                showToast('PDF解析失败，请检查文件是否损坏或加密');
                removePdfFile();
            } finally {
                pdfParsing.value = false;
                e.target.value = ''; // 重置input以允许重复选择同一文件
            }
        };

        const removePdfFile = () => {
            summaryPdfFileName.value = '';
            summaryText.value = '';
        };

        const handleSummary = async () => {
            if (!summaryText.value.trim()) { showToast('请输入需要摘要的文本'); return; }
            summarizing.value = true;
            summaryResult.value = null;
            const body = {
                text: summaryText.value,
                level: summaryLevel.value,
                sourceType: summarySourceType.value
            };
            try {
                if (health.cozeEnabled) {
                    summaryStreaming.value = true;
                    summaryResult.value = {
                        title: '摘要生成中...',
                        simple: '',
                        standard: '',
                        detailed: '',
                        keyPoints: []
                    };
                    await runCozeStream({ module: 'summary', ...body }, {
                        onDelta: (chunk) => {
                            const tab = summaryLevel.value;
                            summaryResult.value[tab] = (summaryResult.value[tab] || '') + chunk;
                            summaryResult.value.standard = (summaryResult.value.standard || '') + chunk;
                        },
                        onDone: (result) => {
                            summaryResult.value = result;
                            summaryStreaming.value = false;
                        },
                        onError: (msg) => {
                            summaryStreaming.value = false;
                            showToast(msg);
                        }
                    });
                } else {
                    summaryResult.value = await api('/api/summaries', {
                        method: 'POST',
                        body: JSON.stringify(body)
                    });
                }
            } finally {
                summarizing.value = false;
                summaryStreaming.value = false;
            }
        };

        const copySummary = (level) => {
            const text = summaryResult.value ? summaryResult.value[level] || '' : '';
            if (!text) { showToast('暂无该版本内容'); return; }
            copyToClipboard(text);
            showToast('已复制到剪贴板');
        };

        const exportSummary = () => {
            if (!summaryResult.value) return;
            const content = [
                '标题：' + (summaryResult.value.title || '学习摘要'),
                '',
                '【极简版】',
                summaryResult.value.simple || '',
                '',
                '【标准版】',
                summaryResult.value.standard || '',
                '',
                '【详细版】',
                summaryResult.value.detailed || '',
                '',
                '关键要点：' + (summaryResult.value.keyPoints || []).join('；')
            ].join('\n');
            const blob = new Blob([content], { type: 'text/plain;charset=UTF-8' });
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = '学习摘要_' + new Date().toISOString().slice(0, 10) + '.txt';
            a.click();
            URL.revokeObjectURL(url);
            showToast('摘要已导出');
        };

        const copySolveResult = () => {
            if (!solveResult.value) return;
            const parts = [];
            if (solveResult.value.knowledgePoint) parts.push('知识点：' + solveResult.value.knowledgePoint);
            if (solveResult.value.answer) parts.push('答案：' + solveResult.value.answer);
            if (solveResult.value.steps) parts.push('步骤：\n' + solveResult.value.steps.map((s, i) => (i + 1) + '. ' + s).join('\n'));
            copyToClipboard(parts.join('\n\n'));
            showToast('已复制到剪贴板');
        };

        const copyToClipboard = (text) => {
            navigator.clipboard.writeText(text).catch(() => {
                const ta = document.createElement('textarea');
                ta.value = text;
                document.body.appendChild(ta);
                ta.select();
                document.execCommand('copy');
                document.body.removeChild(ta);
            });
        };

        /* --- Mistakes --- */
        const loadMistakes = async () => {
            try {
                const data = await api('/api/mistakes');
                mistakes.value = data.items || [];
                await nextTick();
                renderMistakeCharts();
            } catch (e) { /* silent */ }
        };

        const filterMistakes = () => { /* computed already handles this */ };

        const handleAddMistake = async () => {
            if (!newMistake.question.trim()) { showToast('请输入题目内容'); return; }
            try {
                await api('/api/mistakes', {
                    method: 'POST',
                    body: JSON.stringify({ ...newMistake })
                });
                showToast('错题已保存');
                newMistake.question = '';
                newMistake.analysis = '';
                newMistake.knowledgePoint = '';
                showAddMistake.value = false;
                await loadMistakes();
            } catch (e) { /* handled */ }
        };

        const deleteMistake = async (id) => {
            const confirmed = await showConfirm('确定删除这道错题吗？删除后不可恢复。', '删除确认', 'danger');
            if (!confirmed) return;
            try {
                await api('/api/mistakes/' + id, { method: 'DELETE' });
                showToast('已删除');
                await loadMistakes();
            } catch (e) { /* handled */ }
        };

        let reasonChartInstance = null;
        let topicChartInstance = null;
        const renderMistakeCharts = () => {
            if (!reasonChart.value || !topicChart.value) return;

            // Reason distribution
            const reasons = {};
            mistakes.value.forEach(m => {
                const r = m.reason || '其他';
                reasons[r] = (reasons[r] || 0) + 1;
            });

            if (reasonChartInstance) reasonChartInstance.destroy();
            reasonChartInstance = new Chart(reasonChart.value, {
                type: 'doughnut',
                data: {
                    labels: Object.keys(reasons),
                    datasets: [{
                        data: Object.values(reasons),
                        backgroundColor: ['#1677FF', '#FF6B6B', '#FFD93D', '#6BCB77', '#4D96FF']
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: { legend: { position: 'bottom' } }
                }
            });

            // Topic distribution
            const topics = {};
            mistakes.value.forEach(m => {
                const t = m.knowledgePoint || '基础概念';
                topics[t] = (topics[t] || 0) + 1;
            });

            if (topicChartInstance) topicChartInstance.destroy();
            topicChartInstance = new Chart(topicChart.value, {
                type: 'bar',
                data: {
                    labels: Object.keys(topics),
                    datasets: [{
                        label: '错误次数',
                        data: Object.values(topics),
                        backgroundColor: '#1677FF',
                        borderRadius: 4
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: { legend: { display: false } },
                    scales: { y: { beginAtZero: true, ticks: { stepSize: 1 } } }
                }
            });
        };

        /* --- Report --- */
        const loadReport = async () => {
            try {
                const data = await api('/api/report');
                Object.assign(report, data);
                if (health.cozeEnabled) {
                    try {
                        const last = await api('/api/coze/report/analysis');
                        if (last.analysis) reportAiText.value = last.analysis;
                    } catch (e) { /* silent */ }
                }
                await nextTick();
                renderMasteryChart();
            } catch (e) { /* silent */ }
        };

        const generateReportAi = async () => {
            if (!health.cozeEnabled) {
                showToast('请先配置 COZE_PAT_TOKEN');
                return;
            }
            reportAiLoading.value = true;
            reportAiText.value = '';
            try {
                await runCozeStream({ module: 'report', message: '' }, {
                    onDelta: (chunk) => { reportAiText.value += chunk; },
                    onDone: (result) => {
                        reportAiText.value = result.analysis || reportAiText.value;
                        reportAiLoading.value = false;
                    },
                    onError: (msg) => {
                        showToast(msg);
                        reportAiLoading.value = false;
                    }
                });
            } catch (e) {
                reportAiLoading.value = false;
            }
        };

        const initCozeSdk = async () => {
            if (!window.CozeClient || cozeWebClient) return;
            try {
                const cfg = await window.CozeClient.fetchConfig();
                health.cozeEnabled = !!cfg.cozeEnabled;
                health.botId = cfg.botId || '';
                if (cfg.cozeEnabled && cfg.botId) {
                    cozeWebClient = window.CozeClient.initWebChatSdk(cfg.botId);
                }
            } catch (e) {
                console.warn('Coze SDK init skipped', e);
            }
        };

        let masteryChartInstance = null;
        const renderMasteryChart = () => {
            if (!masteryChart.value || !report.masteryMap) return;
            if (masteryChartInstance) masteryChartInstance.destroy();
            masteryChartInstance = new Chart(masteryChart.value, {
                type: 'bar',
                data: {
                    labels: report.masteryMap.map(m => m.label),
                    datasets: [{
                        label: '掌握度',
                        data: report.masteryMap.map(m => m.value),
                        backgroundColor: report.masteryMap.map(m => {
                            const v = m.value;
                            if (v >= 80) return '#6BCB77';
                            if (v >= 60) return '#FFD93D';
                            return '#FF6B6B';
                        }),
                        borderRadius: 6
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    indexAxis: 'y',
                    plugins: { legend: { display: false } },
                    scales: { x: { min: 0, max: 100, ticks: { callback: v => v + '%' } } }
                }
            });
        };

        const getHeatColor = (count) => {
            if (count >= 5) return '#FF6B6B';
            if (count >= 3) return '#FFD93D';
            if (count >= 1) return '#FFE8A1';
            return '#E8F4FD';
        };

        const handleGeneratePlan = async () => {
            if (!planGoal.value.trim()) { showToast('请输入学习目标'); return; }
            planGenerating.value = true;
            try {
                currentPlan.value = await api('/api/plan', {
                    method: 'POST',
                    body: JSON.stringify({
                        goal: planGoal.value,
                        weakPoint: planWeakPoint.value || '全部知识点',
                        days: parseInt(planDays.value) || 7
                    })
                });
            } finally { planGenerating.value = false; }
        };

        /* --- Profile --- */
        const loadProfileData = async () => {
            try {
                const data = await api('/api/profile');
                Object.assign(profile, data);
                Object.assign(profileForm, data);
                try { const h = await api('/api/health'); Object.assign(health, h); } catch (e) { /* */ }
            } catch (e) { /* silent */ }
        };

        const saveProfile = async () => {
            try {
                const data = await api('/api/profile', {
                    method: 'POST',
                    body: JSON.stringify({ ...profileForm })
                });
                Object.assign(profile, data);
                applyTheme();
                showToast('资料已保存');
            } catch (e) { /* handled */ }
        };

        const applyTheme = () => {
            document.body.classList.toggle('theme-dark', profileForm.darkMode);
        };

        const fontSizeMap = { 1: '0.85', 2: '0.92', 3: '1.0', 4: '1.12', 5: '1.25' };
        const fontSizeClassMap = { 1: 'zoom-xs', 2: 'zoom-sm', 3: '', 4: 'zoom-lg', 5: 'zoom-xl' };
        const applyFontSize = () => {
            // 移除所有旧的缩放class
            document.body.classList.remove('zoom-xs', 'zoom-sm', 'zoom-lg', 'zoom-xl');
            // 添加新的缩放class
            const cls = fontSizeClassMap[fontSizeLevel.value];
            if (cls) document.body.classList.add(cls);
            localStorage.setItem('fontSizeLevel', fontSizeLevel.value);
        };

        const adjustFontSize = (delta) => {
            const newVal = Math.max(1, Math.min(5, fontSizeLevel.value + delta));
            if (newVal !== fontSizeLevel.value) {
                fontSizeLevel.value = newVal;
                applyFontSize();
            }
        };

        // 翻译字典
        const zhToEn = {
            // 导航
            '首页': 'Home', 'AI解题': 'AI Solve', '文本摘要': 'Summary',
            '错题本': 'Mistakes', '学习报告': 'Report', '个人中心': 'Profile',
            // 通用
            '智能学习助手': 'AI Learning Assistant',
            '生成摘要': 'Generate Summary', '摘要生成中...': 'Generating...', '保存资料': 'Save Profile',
            '删除': 'Delete', '取消': 'Cancel', '确认': 'Confirm', '关闭': 'Close',
            '搜索': 'Search', '提交': 'Submit', '发送': 'Send', '编辑': 'Edit',
            // 个人中心
            '个人资料': 'Profile Info', '显示设置': 'Display Settings', '夜间模式': 'Dark Mode',
            '字体大小': 'Font Size', '页面翻译': 'Translation', 'AI 设置': 'AI Settings',
            '危险操作': 'Danger Zone', '关于': 'About',
            '昵称': 'Nickname', '年级': 'Grade', '学习目标': 'Learning Goal',
            '目标考试日期': 'Target Exam Date', '个人简介': 'Bio',
            '深色背景，适合夜间学习': 'Dark background for night study',
            '调整界面文字大小': 'Adjust text size',
            '已开启英文翻译模式': 'English translation is ON',
            '将界面文本翻译为英文': 'Translate UI to English',
            '特小': 'XS', '小': 'S', '标准': 'M', '大': 'L', '特大': 'XL',
            // 文本摘要
            '粘贴文本': 'Paste Text', '上传PDF': 'Upload PDF',
            '支持粘贴文本或上传PDF，生成多版本摘要': 'Paste text or upload PDF to generate summaries',
            '极简版（要点提炼）': 'Brief (Key Points)', '标准版（适中篇幅）': 'Standard',
            '详细版（完整梳理）': 'Detailed (Full)',
            '在此粘贴需要总结的文本内容，支持长文本...': 'Paste the text you want to summarize...',
            '点击或拖拽上传 PDF 文件': 'Click or drag to upload a PDF file',
            '支持 .pdf 格式，文件将在浏览器本地解析': 'Supports .pdf format, parsed locally in browser',
            '正在解析PDF文档，请稍候...': 'Parsing PDF, please wait...',
            '摘要结果': 'Summary Result', '复制': 'Copy', '导出TXT': 'Export TXT',
            '关键要点': 'Key Points', '暂无该版本内容': 'No content available',
            '已复制到剪贴板': 'Copied to clipboard', '摘要已导出': 'Summary exported',
            '请输入需要摘要的文本': 'Please enter text to summarize',
            'PDF解析失败，请检查文件是否损坏或加密': 'PDF parse failed. Check if file is corrupted or encrypted.',
            'PDF解析成功，共': 'PDF parsed successfully, ', '页，已提取文本': ' pages, text extracted',
            '请选择PDF文件': 'Please select a PDF file',
            // 错题本
            '自动收录解题中的错题，支持手动添加': 'Auto-collect mistakes from solving, manual add supported',
            '全部学科': 'All Subjects', '搜索知识点...': 'Search knowledge point...',
            '+ 手动添加错题': '+ Add Mistake',
            '题目：': 'Question: ', '解析：': 'Analysis: ',
            '确定删除这道错题吗？删除后不可恢复。': 'Are you sure? This cannot be undone.',
            '删除确认': 'Delete Confirmation', '已删除': 'Deleted',
            // 首页
            '今日学习建议': "Today's Tips",
            '做题优先抓概念定义、结论、方法和刷题套路': 'Focus on concepts, conclusions, methods and patterns',
            '退出登录': 'Logout',
            // 登录
            '登录账号': 'Sign In', '注册账号': 'Sign Up', '用户名': 'Username',
            '密码': 'Password', '确认密码': 'Confirm Password', '邮箱': 'Email',
            '登录': 'Login', '注册': 'Register', '没有账号？立即注册': 'No account? Sign up',
            '已有账号？去登录': 'Have an account? Sign in',
            // 通用提示
            '加载中...': 'Loading...', '资料已保存': 'Profile saved',
        };
        let originalTexts = null;

        const applyTranslation = () => {
            const appEl = document.getElementById('app');
            if (!appEl) return;
            if (translateEnabled.value) {
                // 备份原始文本并翻译
                if (!originalTexts) {
                    originalTexts = [];
                    const walker = document.createTreeWalker(appEl, NodeFilter.SHOW_TEXT);
                    while (walker.nextNode()) {
                        const node = walker.currentNode;
                        if (node.textContent.trim() && node.parentElement &&
                            !['SCRIPT','STYLE','INPUT','TEXTAREA'].includes(node.parentElement.tagName)) {
                            originalTexts.push({ node, original: node.textContent });
                        }
                    }
                }
                originalTexts.forEach(({ node, original }) => {
                    const trimmed = original.trim();
                    node.textContent = zhToEn[trimmed] || original;
                });
                document.documentElement.setAttribute('lang', 'en');
            } else {
                // 恢复原始文本
                if (originalTexts) {
                    originalTexts.forEach(({ node, original }) => {
                        node.textContent = original;
                    });
                }
                document.documentElement.setAttribute('lang', 'zh-CN');
            }
            localStorage.setItem('translateEnabled', translateEnabled.value ? '1' : '0');
        };

        const confirmReset = async () => {
            const confirmed1 = await showConfirm('确定要清空所有学习记录吗？此操作不可撤销！', '清空确认', 'danger');
            if (!confirmed1) return;
            const confirmed2 = await showConfirm('再次确认：将删除所有解题记录、错题本和对话历史。', '二次确认', 'danger');
            if (!confirmed2) return;
            try {
                await api('/api/reset', { method: 'POST' });
                showToast('所有记录已清空');
                mistakes.value = [];
                solveResult.value = null;
                summaryResult.value = null;
                currentPlan.value = null;
                await loadDashboard();
            } catch (e) { /* handled */ }
        };

        /* ========== Lifecycle ========== */
        onMounted(async () => {
            await checkAuth();
            if (!isLoggedIn.value) return;
            await loadDashboard();
            await loadProfileData();
            await initCozeSdk();
            initVoice();
            if (profileForm.darkMode) document.body.classList.add('theme-dark');
            // 恢复字体大小设置
            const savedFontSize = localStorage.getItem('fontSizeLevel');
            if (savedFontSize) { fontSizeLevel.value = parseInt(savedFontSize); applyFontSize(); }
            // 恢复翻译设置
            if (localStorage.getItem('translateEnabled') === '1') {
                translateEnabled.value = true;
                await nextTick();
                applyTranslation();
            }
        });

        // Watch for auth view to show 3D scene
        const showAuthView = computed(() => !isLoggedIn.value && !authChecking.value);
        watch([isLoggedIn, authChecking], async () => {
            await nextTick();
            if (!isLoggedIn.value && !authChecking.value) {
                // 等待 Vue 渲染完成后初始化 3D 场景
                setTimeout(() => {
                    if (window.initAuth3DScene) window.initAuth3DScene();
                }, 200);
            }
        });

        // Watch mistakes for chart updates
        watch(mistakes, () => {
            nextTick(() => renderMistakeCharts());
        }, { deep: true });

        return {
            /* Icons */
            I,
            /* Auth */
            isLoggedIn, authPage, authUsername, authPassword, authPasswordConfirm, authEmail,
            authChecking, authLoading, authError, currentUser,
            switchAuth, handleLogin, handleRegister, handleLogout,
            /* App */
            currentPage, sidebarCollapsed, greeting, dailyTip, toast, confirmDialog, handleConfirmOk, handleConfirmCancel, navItems,
            dashboard, health, profile, profileForm,
            solveInputType, solveSubject, solveStyle, solveQuestion, solveIsCorrect, solveAddMistake, solving, solveResult, solveStreaming,
            quickSubject, quickQuestion,
            capturedImage, fileInput, videoPreview, canvasPreview,
            isListening, voiceText, voiceSupported,
            followUpText, followUpMessages,
            summarySourceType, summaryLevel, summaryText, summarizing, summaryResult, summaryActiveTab, summaryStreaming,
            summaryPdfFileName, pdfParsing,
            handlePdfUpload, removePdfFile,
            mistakes, showAddMistake, mistakeFilterSubject, mistakeFilterKeyword, filteredMistakes, newMistake,
            reasonChart, topicChart,
            report, masteryChart,
            planGoal, planWeakPoint, planDays, planGenerating, currentPlan,
            navigate, showToast, loadDashboard, getStatIcon, getActionIcon, getSubjectIcon, quickSolve,
            handleSolve, handleImageUpload, startCamera, handleImageSolve,
            toggleVoice, handleVoiceSolve,
            sendFollowUp,
            handleSummary, copySummary, exportSummary,
            copySolveResult,
            loadMistakes, filterMistakes, handleAddMistake, deleteMistake,
            loadReport, getHeatColor, handleGeneratePlan, generateReportAi, reportAiText, reportAiLoading,
            loadProfileData, saveProfile, applyTheme, confirmReset,
            fontSizeLevel, fontSizeLabel, translateEnabled,
            adjustFontSize, applyFontSize, applyTranslation,
        };
    }
});

app.mount('#app');
