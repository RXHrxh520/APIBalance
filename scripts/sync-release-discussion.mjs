#!/usr/bin/env node
/**
 * 把 GitHub Release 同步为讨论区 Announcements 公告。
 *
 * 规则：
 * - 定时任务只补发「发布已满 ANNOUNCE_DELAY_HOURS（默认 12 小时）且仍未发公告」的 Release；
 * - workflow_dispatch 传 tag 时立即处理该 Release，已有公告不会重复创建；
 * - 发布正文原样发到 Announcements，标题优先取正文 H1，其次按 tag 生成；
 * - GitHub 官方目前没有讨论置顶写接口，脚本会核对置顶状态并在日志/Step Summary 给出
 *   需要手动取消和置顶的讨论链接，不会假装已置顶。
 *
 * 环境变量：GITHUB_TOKEN、GITHUB_REPOSITORY、TAG、RELEASE_TAG、FORCE、DRY_RUN、
 * GITHUB_STEP_SUMMARY、RELEASE_DISCUSSION_SINCE、ANNOUNCE_DELAY_HOURS。
 */
import fs from 'node:fs';

const token = process.env.GITHUB_TOKEN || '';
const repository = process.env.GITHUB_REPOSITORY || 'RXHrxh520/APIBalance';
const [owner, repo] = repository.split('/');
const apiBase = (process.env.GITHUB_API_URL || 'https://api.github.com').replace(/\/$/, '');
const graphqlUrl = (process.env.GITHUB_GRAPHQL_URL || `${apiBase}/graphql`).replace(/\/$/, '');
const manualTag = (process.env.TAG || '').trim();
const eventTag = (process.env.RELEASE_TAG || '').trim();
const force = /^(1|true|yes)$/i.test(process.env.FORCE || '');
const dryRun = /^(1|true|yes)$/i.test(process.env.DRY_RUN || '');
const delayHours = Number(process.env.ANNOUNCE_DELAY_HOURS || '12') || 12;
const since = new Date(process.env.RELEASE_DISCUSSION_SINCE || '2026-12-22T00:00:00Z');

if (!token) {
  console.error('缺少 GITHUB_TOKEN');
  process.exit(1);
}
if (!owner || !repo) {
  console.error(`GITHUB_REPOSITORY 格式无效：${repository}`);
  process.exit(1);
}
if (Number.isNaN(since.getTime())) {
  console.error(`RELEASE_DISCUSSION_SINCE 无效：${process.env.RELEASE_DISCUSSION_SINCE}`);
  process.exit(1);
}

const headers = {
  Authorization: `Bearer ${token}`,
  Accept: 'application/vnd.github+json',
  'X-GitHub-Api-Version': '2022-11-28',
  'User-Agent': 'APIBalance-release-discussion-sync',
};

async function rest(path) {
  const res = await fetch(`${apiBase}${path}`, { headers });
  const text = await res.text();
  let data;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = text;
  }
  if (!res.ok) {
    throw new Error(`REST ${path} 失败：HTTP ${res.status} ${typeof data === 'string' ? data : JSON.stringify(data)}`);
  }
  return data;
}

async function graphql(query, variables) {
  const res = await fetch(graphqlUrl, {
    method: 'POST',
    headers: { ...headers, 'Content-Type': 'application/json' },
    body: JSON.stringify({ query, variables }),
  });
  const text = await res.text();
  let payload;
  try {
    payload = JSON.parse(text);
  } catch {
    throw new Error(`GraphQL 返回非 JSON：HTTP ${res.status} ${text.slice(0, 500)}`);
  }
  if (!res.ok || (Array.isArray(payload.errors) && payload.errors.length)) {
    throw new Error(`GraphQL 失败：HTTP ${res.status} ${JSON.stringify(payload.errors || payload)}`);
  }
  return payload.data;
}

function sameTag(a, b) {
  const norm = (s) => String(s || '').trim().replace(/^v/i, '');
  return norm(a) === norm(b);
}

function normalizeTag(tag) {
  const norm = String(tag || '').trim();
  return /^v/i.test(norm) ? norm : `v${norm}`;
}

function escapeRegExp(s) {
  return s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

function announcementExists(discussions, tag) {
  const version = String(tag || '').replace(/^v/i, '');
  const pattern = new RegExp(`(^|[^0-9.])v?${escapeRegExp(version)}(?![0-9.])`, 'i');
  return discussions.find((d) => {
    if (!d.category || d.category.slug !== 'announcements') return false;
    return pattern.test(d.title || '');
  }) || null;
}

function titleForRelease(release) {
  const heading = String(release.body || '')
    .split(/\r?\n/)
    .map((line) => line.trim())
    .find((line) => /^#\s+\S/.test(line));
  if (heading) return heading.replace(/^#\s+/, '').trim().slice(0, 120);
  const name = String(release.name || '').trim();
  if (name && /^apibalance\b/i.test(name)) return name.slice(0, 120);
  return `APIBalance ${normalizeTag(release.tag_name)} 更新公告`;
}

function isManual() {
  return Boolean(manualTag);
}

function releaseAgeHours(release, now = new Date()) {
  const published = new Date(release.published_at || release.created_at || 0);
  return (now.getTime() - published.getTime()) / 3600000;
}

function summarizePinState(pinnedNodes, target) {
  const pinnedNumbers = new Set(pinnedNodes.map((n) => n.discussion && n.discussion.number).filter(Boolean));
  const targets = target ? [target] : [];
  const unpin = pinnedNodes.filter((n) => n.discussion && !targets.some((t) => t.number === n.discussion.number));
  return { pinnedNumbers, unpin };
}

async function main() {
  const releases = await rest(`/repos/${owner}/${repo}/releases?per_page=100`);
  const repositoryData = await graphql(
    `query($owner: String!, $name: String!) {
      repository(owner: $owner, name: $name) {
        id
        discussionCategories(first: 50) {
          nodes { id name slug }
        }
        discussions(first: 100, orderBy: { field: CREATED_AT, direction: DESC }) {
          nodes {
            id number title url createdAt
            category { id name slug }
          }
        }
        pinnedDiscussions(first: 20) {
          nodes {
            id
            discussion { id number title url }
          }
        }
      }
    }`,
    { owner, name: repo },
  );

  const repoData = repositoryData.repository;
  if (!repoData) throw new Error(`找不到仓库 ${repository}`);
  const categories = repoData.discussionCategories.nodes || [];
  const announcements = categories.find((c) => c.slug === 'announcements') ||
    categories.find((c) => /^announcements$/i.test(c.name || ''));
  if (!announcements) throw new Error('仓库没有 Announcements 讨论分类');
  if (!repoData.discussions) throw new Error('无法读取讨论列表（需要 discussions:read 权限）');

  const discussions = repoData.discussions.nodes || [];
  const pinned = repoData.pinnedDiscussions.nodes || [];
  const now = new Date();
  const explicitTag = manualTag || eventTag;
  let targets = [];

  if (explicitTag) {
    const found = releases.find((r) => !r.draft && sameTag(r.tag_name, explicitTag));
    if (!found) throw new Error(`找不到已发布的 Release：${explicitTag}`);
    if (eventTag && !manualTag && !force && releaseAgeHours(found, now) < delayHours) {
      console.log(`Release ${found.tag_name} 发布未满 ${delayHours} 小时（${releaseAgeHours(found, now).toFixed(2)}h），等待定时任务复查。`);
      return;
    }
    targets = [found];
  } else {
    targets = releases.filter((r) => {
      if (r.draft || !r.published_at) return false;
      const published = new Date(r.published_at);
      if (Number.isNaN(published.getTime())) return false;
      if (published < since) return false;
      if (published.getTime() > now.getTime() - delayHours * 3600000) return false;
      return true;
    });
  }

  if (!targets.length) {
    console.log(`没有需要补发公告的 Release（等待满 ${delayHours} 小时，时间基准 ${since.toISOString()}）。`);
    return;
  }

  const created = [];
  const existing = [];
  for (const release of targets) {
    const tag = normalizeTag(release.tag_name);
    const old = announcementExists(discussions, tag);
    if (old) {
      console.log(`Release ${tag} 已有公告 #${old.number}：${old.url}`);
      existing.push({ release, discussion: old });
      const pinnedNumbers = new Set(pinned.map((n) => n.discussion && n.discussion.number));
      if (!pinnedNumbers.has(old.number)) {
        console.log(`::warning::公告 #${old.number} 不在置顶列表；如它是最新公告，请手动置顶。`);
      }
      continue;
    }

    const title = titleForRelease(release);
    const body = (release.body || '').trim() || `${title}\n\nRelease：${release.html_url}`;
    if (dryRun) {
      console.log(`[dry-run] 将创建讨论：${title}（${tag}，正文 ${body.length} 字）`);
      continue;
    }

    const result = await graphql(
      `mutation($input: CreateDiscussionInput!) {
        createDiscussion(input: $input) {
          discussion { id number title url }
        }
      }`,
      {
        input: {
          repositoryId: repoData.id,
          categoryId: announcements.id,
          title,
          body,
        },
      },
    );
    const discussion = result.createDiscussion.discussion;
    discussions.unshift({ ...discussion, category: announcements });
    console.log(`已创建公告 #${discussion.number}：${discussion.title} ${discussion.url}`);
    created.push({ release, discussion });
  }

  const latestTarget = created.at(-1) || existing.at(-1) || null;
  const pinState = summarizePinState(pinned, latestTarget ? latestTarget.discussion : null);
  const summary = [];
  summary.push('## Release 讨论区公告同步');
  summary.push('');
  if (created.length) {
    for (const item of created) {
      summary.push(`- 已发布公告：[${item.discussion.title} #${item.discussion.number}](${item.discussion.url})`);
    }
  }
  if (existing.length) {
    for (const item of existing) {
      summary.push(`- 已有公告：[${item.discussion.title} #${item.discussion.number}](${item.discussion.url})`);
    }
  }

  if (latestTarget) {
    const targetNumber = latestTarget.discussion.number;
    if (pinState.pinnedNumbers.has(targetNumber) && pinState.unpin.length === 0) {
      summary.push(`- 置顶状态：#${targetNumber} 已在置顶列表且没有其他旧置顶。`);
    } else {
      const msg = `GitHub 当前没有讨论置顶/取消置顶的公开写接口，无法自动完成置顶。请手动置顶 #${targetNumber}（${latestTarget.discussion.url}）并取消其余旧置顶。`;
      console.log(`::warning::${msg}`);
      summary.push(`- 置顶状态：**需要手动处理**。${msg}`);
      for (const item of pinState.unpin) {
        summary.push(`  - 待取消置顶：#${item.discussion.number} ${item.discussion.title} ${item.discussion.url}`);
      }
    }
  }
  summary.push('');

  const summaryText = summary.join('\n');
  console.log(summaryText);
  if (process.env.GITHUB_STEP_SUMMARY) {
    fs.appendFileSync(process.env.GITHUB_STEP_SUMMARY, `${summaryText}\n`);
  }
}

main().catch((err) => {
  console.error(err && err.stack ? err.stack : String(err));
  process.exit(1);
});