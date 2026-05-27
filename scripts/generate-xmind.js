const fs = require('fs');
const path = require('path');

function crc32(buf) {
    let crc = -1;
    for (let i = 0; i < buf.length; i++) {
        crc = (crc >>> 8) ^ crcTable[(crc ^ buf[i]) & 0xff];
    }
    return (crc ^ -1) >>> 0;
}

const crcTable = new Uint32Array(256);
for (let i = 0; i < 256; i++) {
    let c = i;
    for (let j = 0; j < 8; j++) {
        c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
    }
    crcTable[i] = c;
}

function createZipEntry(name, data) {
    const nameBuf = Buffer.from(name, 'utf8');
    const dataBuf = Buffer.from(data, 'utf8');

    const header = Buffer.alloc(30 + nameBuf.length);
    header.writeUInt32LE(0x04034b50, 0);
    header.writeUInt16LE(20, 4);
    header.writeUInt16LE(0, 6);
    header.writeUInt16LE(0, 8);
    header.writeUInt16LE(0, 10);
    header.writeUInt16LE(0, 12);
    header.writeUInt32LE(dataBuf.length, 14);
    header.writeUInt32LE(crc32(dataBuf), 18);
    header.writeUInt16LE(nameBuf.length, 26);
    header.writeUInt16LE(0, 28);
    nameBuf.copy(header, 30);

    const dataDescriptor = Buffer.alloc(16);
    dataDescriptor.writeUInt32LE(0x08074b50, 0);
    dataDescriptor.writeUInt32LE(crc32(dataBuf), 4);
    dataDescriptor.writeUInt32LE(dataBuf.length, 8);
    dataDescriptor.writeUInt32LE(dataBuf.length, 12);

    return { header, dataBuf, dataDescriptor, name, size: dataBuf.length, crc: crc32(dataBuf) };
}

function createXMindFile(outputPath) {
    const contentXml = `<?xml version="1.0" encoding="UTF-8" standalone="no"?>
<xmap-content xmlns="urn:xmind:xmap:xmlns:content:2.0">
    <sheet id="sheet1">
        <title>智能学习助手</title>
        <topic id="root">
            <title>智能学习助手</title>
            <children>
                <topics>
                    <topic id="solve"><title>AI智能解题</title>
                        <children>
                            <topics>
                                <topic id="input"><title>输入方式</title></topic>
                                <topic id="subject"><title>学科选择</title></topic>
                                <topic id="style"><title>讲解风格</title></topic>
                                <topic id="output"><title>输出内容</title></topic>
                            </topics>
                        </children>
                    </topic>
                    <topic id="summary"><title>文本摘要</title>
                        <children>
                            <topics>
                                <topic id="input_type"><title>文本/PDF</title></topic>
                                <topic id="level"><title>摘要级别</title></topic>
                                <topic id="export"><title>导出功能</title></topic>
                            </topics>
                        </children>
                    </topic>
                    <topic id="mistakes"><title>错题本</title>
                        <children>
                            <topics>
                                <topic id="auto_add"><title>自动收录</title></topic>
                                <topic id="manual"><title>手动管理</title></topic>
                                <topic id="analysis"><title>统计分析</title></topic>
                            </topics>
                        </children>
                    </topic>
                    <topic id="report"><title>学习报告</title>
                        <children>
                            <topics>
                                <topic id="stats"><title>数据统计</title></topic>
                                <topic id="chart"><title>掌握度图表</title></topic>
                                <topic id="ai_analysis"><title>AI分析</title></topic>
                                <topic id="plan"><title>学习计划</title></topic>
                            </topics>
                        </children>
                    </topic>
                    <topic id="profile"><title>个人中心</title>
                        <children>
                            <topics>
                                <topic id="info"><title>个人资料</title></topic>
                                <topic id="display"><title>显示设置</title></topic>
                                <topic id="ai_status"><title>AI状态</title></topic>
                            </topics>
                        </children>
                    </topic>
                    <topic id="auth"><title>用户认证</title>
                        <children>
                            <topics>
                                <topic id="login"><title>登录</title></topic>
                                <topic id="register"><title>注册</title></topic>
                            </topics>
                        </children>
                    </topic>
                </topics>
            </children>
        </topic>
    </sheet>
</xmap-content>`;

    const metadataXml = `<?xml version="1.0" encoding="UTF-8" standalone="no"?>
<metadata xmlns="urn:xmind:xmap:xmlns:metadata:2.0">
    <creator>AI Learning Assistant</creator>
    <created>2026-05-27T00:00:00Z</created>
    <modified>2026-05-27T00:00:00Z</modified>
</metadata>`;

    const manifestXml = `<?xml version="1.0" encoding="UTF-8" standalone="no"?>
<manifest xmlns="urn:xmind:xmap:xmlns:manifest:2.0">
    <file-entry path="content.xml" media-type="text/xml"/>
    <file-entry path="metadata.xml" media-type="text/xml"/>
</manifest>`;

    const entries = [
        createZipEntry('content.xml', contentXml),
        createZipEntry('metadata.xml', metadataXml),
        createZipEntry('META-INF/manifest.xml', manifestXml)
    ];

    let offset = 0;
    const centralDir = [];

    entries.forEach(entry => {
        const cdEntry = Buffer.alloc(46 + entry.header.readUInt16LE(26));
        cdEntry.writeUInt32LE(0x02014b50, 0);
        cdEntry.writeUInt16LE(20, 4);
        cdEntry.writeUInt16LE(20, 6);
        cdEntry.writeUInt16LE(0, 8);
        cdEntry.writeUInt16LE(0, 10);
        cdEntry.writeUInt16LE(0, 12);
        cdEntry.writeUInt32LE(entry.crc, 16);
        cdEntry.writeUInt32LE(entry.size, 20);
        cdEntry.writeUInt32LE(entry.size, 24);
        cdEntry.writeUInt16LE(entry.header.readUInt16LE(26), 28);
        cdEntry.writeUInt16LE(0, 30);
        cdEntry.writeUInt16LE(0, 32);
        cdEntry.writeUInt16LE(0, 34);
        cdEntry.writeUInt32LE(0, 36);
        cdEntry.writeUInt32LE(offset, 42);
        entry.header.slice(30, 30 + entry.header.readUInt16LE(26)).copy(cdEntry, 46);
        centralDir.push(cdEntry);
        offset += entry.header.length + entry.size + entry.dataDescriptor.length;
    });

    const cdOffset = offset;
    const cdSize = centralDir.reduce((sum, e) => sum + e.length, 0);

    entries.forEach(entry => {
        offset += entry.header.length + entry.size + entry.dataDescriptor.length;
    });
    centralDir.forEach(e => { offset += e.length; });

    const eocd = Buffer.alloc(22);
    eocd.writeUInt32LE(0x06054b50, 0);
    eocd.writeUInt16LE(0, 4);
    eocd.writeUInt16LE(0, 6);
    eocd.writeUInt16LE(entries.length, 8);
    eocd.writeUInt16LE(entries.length, 10);
    eocd.writeUInt32LE(cdSize, 12);
    eocd.writeUInt32LE(cdOffset, 16);
    eocd.writeUInt16LE(0, 20);

    const buffers = [];
    entries.forEach(entry => {
        buffers.push(entry.header);
        buffers.push(entry.dataBuf);
        buffers.push(entry.dataDescriptor);
    });
    centralDir.forEach(e => buffers.push(e));
    buffers.push(eocd);

    const zipBuffer = Buffer.concat(buffers);
    fs.writeFileSync(outputPath, zipBuffer);

    return outputPath;
}

const outputPath = path.join(__dirname, '../智能学习助手.xmind');
try {
    const result = createXMindFile(outputPath);
    const stats = fs.statSync(outputPath);
    console.log(`XMind文件已生成: ${result} (大小: ${stats.size} bytes)`);
} catch (err) {
    console.error('生成失败:', err.message);
}
