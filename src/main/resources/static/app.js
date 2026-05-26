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
        const health = reactive({ aiEnabled: false });

        // Profile
        const profile = reactive({ name: '学习者', grade: '高一', goal: '', targetExamDate: '', bio: '', darkMode: false });
        const profileForm = reactive({ name: '', grade: '', goal: '', targetExamDate: '', bio: '', darkMode: false });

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

        const quickSolve = async () => {
            if (!quickQuestion.value.trim()) { showToast('请输入题目'); return; }
            solveSubject.value = quickSubject.value;
            solveQuestion.value = quickQuestion.value;
            solving.value = true;
            try {
                solveResult.value = await api('/api/solve', {
                    method: 'POST',
                    body: JSON.stringify({
                        subject: quickSubject.value,
                        question: quickQuestion.value,
                        expectation: '标准讲解',
                        isCorrect: false,
                        addMistake: true
                    })
                });
                currentPage.value = 'solve';
                quickQuestion.value = '';
            } finally { solving.value = false; }
        };

        /* --- Solve --- */
        const handleSolve = async () => {
            if (!solveQuestion.value.trim()) { showToast('请输入题目内容'); return; }
            solving.value = true;
            solveResult.value = null;
            followUpMessages.value = [];
            try {
                solveResult.value = await api('/api/solve', {
                    method: 'POST',
                    body: JSON.stringify({
                        subject: solveSubject.value,
                        question: solveQuestion.value,
                        expectation: solveStyle.value,
                        inputType: 'text',
                        isCorrect: solveIsCorrect.value,
                        addMistake: solveAddMistake.value
                    })
                });
                if (solveAddMistake.value) { showToast('已自动加入错题本'); }
            } catch (e) { /* handled in api */ }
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
        const initVoice = () => {
            const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
            if (SpeechRecognition) {
                voiceSupported.value = true;
                recognition = new SpeechRecognition();
                recognition.lang = 'zh-CN';
                recognition.continuous = true;
                recognition.interimResults = true;
                recognition.onresult = (event) => {
                    let transcript = '';
                    for (let i = event.resultIndex; i < event.results.length; i++) {
                        transcript += event.results[i][0].transcript;
                    }
                    voiceText.value = transcript;
                };
                recognition.onerror = (e) => {
                    isListening.value = false;
                    showToast('语音识别错误: ' + e.error);
                };
                recognition.onend = () => { isListening.value = false; };
            }
        };

        const toggleVoice = () => {
            if (!recognition) return;
            if (isListening.value) {
                recognition.stop();
                isListening.value = false;
            } else {
                voiceText.value = '';
                recognition.start();
                isListening.value = true;
            }
        };

        const handleVoiceSolve = async () => {
            if (!voiceText.value.trim()) { showToast('请先录音'); return; }
            solveQuestion.value = voiceText.value;
            await handleSolve();
        };

        /* --- Follow-up Chat --- */
        const sendFollowUp = async () => {
            const text = followUpText.value.trim();
            if (!text) return;
            followUpMessages.value.push({ id: Date.now(), role: 'user', content: text });
            followUpText.value = '';
            try {
                const data = await api('/api/chat', {
                    method: 'POST',
                    body: JSON.stringify({ message: text })
                });
                followUpMessages.value.push({ id: Date.now() + 1, role: 'assistant', content: data.reply });
            } catch (e) { /* error handled */ }
        };

        /* --- Summary --- */
        const handleSummary = async () => {
            if (!summaryText.value.trim()) { showToast('请输入需要摘要的文本'); return; }
            summarizing.value = true;
            summaryResult.value = null;
            try {
                summaryResult.value = await api('/api/summaries', {
                    method: 'POST',
                    body: JSON.stringify({
                        text: summaryText.value,
                        level: summaryLevel.value,
                        sourceType: summarySourceType.value
                    })
                });
            } finally { summarizing.value = false; }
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
                await api('/api/mistakes', { method: 'DELETE', body: JSON.stringify({ id }) });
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
                await nextTick();
                renderMasteryChart();
            } catch (e) { /* silent */ }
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
            initVoice();
            if (profileForm.darkMode) document.body.classList.add('theme-dark');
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
            solveInputType, solveSubject, solveStyle, solveQuestion, solveIsCorrect, solveAddMistake, solving, solveResult,
            quickSubject, quickQuestion,
            capturedImage, fileInput, videoPreview, canvasPreview,
            isListening, voiceText, voiceSupported,
            followUpText, followUpMessages,
            summarySourceType, summaryLevel, summaryText, summarizing, summaryResult, summaryActiveTab,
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
            loadReport, getHeatColor, handleGeneratePlan,
            loadProfileData, saveProfile, applyTheme, confirmReset
        };
    }
});

app.mount('#app');
