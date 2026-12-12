---
tags: [ftc, admin]
updated: 2026-11-20
---
# Sharing this vault (GitHub, free)

Back to [[FTC Home]]

The vault lives in the team repo, in the `obsidian-vault/` folder:
https://github.com/gopsmonkey/ftc_retroraiders_biobuzz

Anyone with access to the repo can read and edit it. No paid Obsidian plan needed.

> [!warning] The vault is on a branch, not on `main`
> `obsidian-vault/` only exists on the **`team-obsidian-vault`** branch. A plain clone lands on `main`, which holds two Java files and **no vault folder**. Switch the branch first, or you will think the vault is missing.

## First-time setup (each teammate)
1. Install [Obsidian](https://obsidian.md) (free) and [GitHub Desktop](https://desktop.github.com) (or plain git).
2. Clone `gopsmonkey/ftc_retroraiders_biobuzz`. The repo is **public**, so reading it needs no invite.
3. **Switch to the `team-obsidian-vault` branch.** GitHub Desktop: the *Current branch* menu. Plain git: `git switch team-obsidian-vault`.
   - One-step alternative: `git clone -b team-obsidian-vault https://github.com/gopsmonkey/ftc_retroraiders_biobuzz.git`
4. In Obsidian: **Open folder as vault** → pick the `obsidian-vault` folder inside the clone. Start at `FTC Home`.
5. Pushing changes needs an invite from Sathwik (repo owner). Reading does not.

## Contributing
- **Before you edit:** Pull (GitHub Desktop: *Fetch origin* → *Pull*).
- **After you edit:** Commit with a short message, then Push.
- Optional: the free community plugin **Obsidian Git** (Settings → Community plugins → Browse → "Git") can pull on open and auto-commit/push every few minutes.
- Two people editing the same note at once can cause a merge conflict. Keep edits to your own notes when possible, and pull often.
- Don't commit `.obsidian/workspace.json` (it's per-person and already ignored).

## Where things go
- `Shooter/`: shooter issues, evidence, fixes
- `Robot/`: hardware and tuning
- `Software/`: repo, branches, code notes
- `Game/`: rules, scoring, strategy, other teams
- New topic? Add a note and link it from [[FTC Home]].
