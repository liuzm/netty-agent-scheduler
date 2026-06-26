package com.agent.server.manager;

import com.agent.server.model.TaskTemplate;

import java.util.*;

/**
 * Manages predefined task templates.
 * Currently backed by an in-memory list; can be extended to load from file / ES.
 */
public class TemplateManager {

    private final List<TaskTemplate> templates;

    public TemplateManager() {
        this.templates = buildTemplates();
    }

    public List<TaskTemplate> listTemplates() {
        return Collections.unmodifiableList(templates);
    }

    private List<TaskTemplate> buildTemplates() {
        List<TaskTemplate> list = new ArrayList<>();

        // ── Template 1: Basic HTTP agent ──
        list.add(new TaskTemplate(
                "basic-http",
                "基础网页爬取",
                "对单个网页发起 GET 请求并保存 HTML",
                "示例-基础爬取",
                "https://httpbin.org/html",
                "{\n  \"method\": \"GET\",\n  \"extractText\": true,\n  \"followLinks\": false,\n  \"maxPages\": 1\n}",
                null,
                5
        ));

        // ── Template 2: News site deep crawl ──
        list.add(new TaskTemplate(
                "news-deep",
                "新闻网站深度爬取",
                "递归抓取新闻列表页，采集所有文章标题和正文",
                "新闻采集",
                "https://news.ycombinator.com",
                "{\n  \"method\": \"GET\",\n  \"extractText\": true,\n  \"followLinks\": true,\n  \"maxPages\": 50,\n  \"linkPattern\": \"/item\",\n  \"delay\": 2000\n}",
                "0 0 * * *",
                10
        ));

        // ── Template 3: REST API data collector ──
        list.add(new TaskTemplate(
                "api-collect",
                "API 数据采集",
                "调用 REST API 接口，解析 JSON 响应存入 ES",
                "API-数据采集",
                "https://api.github.com/repos/netty/netty",
                "{\n  \"method\": \"GET\",\n  \"headers\": {\n    \"Accept\": \"application/json\"\n  },\n  \"extractJson\": true,\n  \"fields\": [\"name\", \"stargazers_count\", \"forks_count\"]\n}",
                "*/30 * * * *",
                8
        ));

        // ── Template 4: Scheduled periodic crawl ──
        list.add(new TaskTemplate(
                "periodic-check",
                "定时巡检",
                "每小时检查目标页面更新，记录变更内容",
                "定时巡检",
                "https://example.com/changelog",
                "{\n  \"method\": \"GET\",\n  \"checkUpdate\": true,\n  \"storeDiff\": true,\n  \"delay\": 1000\n}",
                "0 * * * *",
                5
        ));

        // ── Template 5: JS rendered page ──
        list.add(new TaskTemplate(
                "js-page",
                "JS 动态渲染页面",
                "抓取 SPA / JS 动态渲染页面，等待页面加载完成后提取内容",
                "JS-页面爬取",
                "https://example-spa.com",
                "{\n  \"method\": \"GET\",\n  \"renderJs\": true,\n  \"waitTime\": 5000,\n  \"scrollPage\": true,\n  \"extractText\": true\n}",
                null,
                5
        ));

        // ── Template 6: SEO keyword rank tracker ──
        list.add(new TaskTemplate(
                "seo-track",
                "关键词排名追踪",
                "在搜索引擎查询指定关键词，追踪目标站点排名变化",
                "SEO-关键词追踪",
                "https://www.google.com/search",
                "{\n  \"method\": \"GET\",\n  \"keywords\": [\"xxx\"],\n  \"targetDomain\": \"example.com\",\n  \"maxResultPages\": 3\n}",
                "0 6 * * *",
                5
        ));

        // ── Template 7: Shell command ──
        list.add(new TaskTemplate(
                "shell-command",
                "Shell 脚本执行",
                "执行任意 Shell 命令/脚本，支持 stdin 管道、环境变量和超时控制",
                "Shell-命令执行",
                "",
                "{\n  \"executor\": \"shell\",\n  \"command\": \"echo 'Hello Agent' && date\",\n  \"timeoutSeconds\": 30,\n  \"workDir\": \"/tmp\"\n}",
                null,
                5
        ));

        // ── Template 8: Data ETL / Python pipeline ──
        list.add(new TaskTemplate(
                "data-etl",
                "数据清洗 / ETL",
                "运行 Python ETL 脚本，从源端抽取数据、转换后写入目标存储",
                "ETL-数据清洗",
                "",
                "{\n  \"executor\": \"shell\",\n  \"command\": \"python3 /opt/agent/scripts/etl.py --input data.csv --output result.json\",\n  \"timeoutSeconds\": 300,\n  \"workDir\": \"/opt/agent\",\n  \"env\": {\n    \"DB_HOST\": \"localhost\",\n    \"LOG_LEVEL\": \"INFO\"\n  }\n}",
                "0 2 * * *",
                7
        ));

        // ── Template 9: System health check ──
        list.add(new TaskTemplate(
                "health-check",
                "系统健康检查",
                "检查磁盘/内存/CPU/进程，发现异常自动告警",
                "巡检-系统健康",
                "",
                "{\n  \"executor\": \"shell\",\n  \"command\": \"echo '--- Disk ---' && df -h / && echo '--- Memory ---' && free -m && echo '--- Load ---' && uptime\",\n  \"timeoutSeconds\": 15\n}",
                "*/10 * * * *",
                10
        ));

        // ── Template 10: Database backup ──
        list.add(new TaskTemplate(
                "db-backup",
                "数据库备份",
                "执行 mysqldump / pg_dump，压缩并归档到指定目录",
                "备份-数据库",
                "",
                "{\n  \"executor\": \"shell\",\n  \"command\": \"mysqldump -h 127.0.0.1 -u root mydb | gzip > /backup/mydb_$(date +%Y%m%d).sql.gz && echo 'Backup OK'\",\n  \"timeoutSeconds\": 600,\n  \"workDir\": \"/backup\"\n}",
                "0 3 * * *",
                8
        ));

        // ── Template 11: Log analysis ──
        list.add(new TaskTemplate(
                "log-analysis",
                "日志分析",
                "分析 Nginx/App 日志，统计 QPS / 错误率 / Top IP 等关键指标",
                "分析-日志统计",
                "",
                "{\n  \"executor\": \"shell\",\n  \"command\": \"echo 'Top IPs:' && cat /var/log/nginx/access.log | awk '{print $1}' | sort | uniq -c | sort -rn | head -10 && echo 'Status codes:' && cat /var/log/nginx/access.log | awk '{print $9}' | sort | uniq -c | sort -rn\",\n  \"timeoutSeconds\": 45\n}",
                "*/30 * * * *",
                5
        ));

        // ── Template 12: File download & extract ──
        list.add(new TaskTemplate(
                "file-download",
                "文件下载与解压",
                "从远程 URL 下载文件，校验 SHA256 后解压到指定目录",
                "下载-文件同步",
                "https://example.com/data/dataset.tar.gz",
                "{\n  \"executor\": \"shell\",\n  \"command\": \"curl -fsSL '{targetUrl}' -o /tmp/download.tar.gz && tar xzf /tmp/download.tar.gz -C /opt/agent/data/ && echo 'Downloaded and extracted'\",\n  \"timeoutSeconds\": 300\n}",
                "0 4 * * *",
                5
        ));

        // ── Template 13: Uptime / health probe ──
        list.add(new TaskTemplate(
                "uptime-probe",
                "服务探活 / 健康检查",
                "对目标 HTTP 服务发起健康检查，记录响应时间和状态码",
                "探活-健康检查",
                "https://api.example.com/health",
                "{\n  \"executor\": \"http\",\n  \"method\": \"GET\",\n  \"connectTimeout\": 3000,\n  \"readTimeout\": 5000\n}",
                "*/1 * * * *",
                10
        ));

        // ── Template 14: SSL certificate expiry check ──
        list.add(new TaskTemplate(
                "ssl-check",
                "SSL 证书到期检查",
                "检查域名 SSL 证书有效期，到期前 30 天告警",
                "检查-SSL证书",
                "example.com",
                "{\n  \"executor\": \"shell\",\n  \"command\": \"echo | openssl s_client -servername {targetUrl} -connect {targetUrl}:443 2>/dev/null | openssl x509 -noout -dates -subject && echo '---' && echo | openssl s_client -servername {targetUrl} -connect {targetUrl}:443 2>/dev/null | openssl x509 -noout -checkend 2592000\",\n  \"timeoutSeconds\": 15\n}",
                "0 9 * * *",
                7
        ));

        return list;
    }
}
