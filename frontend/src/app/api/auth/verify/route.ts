import { NextRequest, NextResponse } from 'next/server';

interface JudgeProfile {
  id: string;
  name: string;
  title: string;
  code: string;
}

const DEFAULT_MASTER_PASSCODES = ['novera2026', 'admin2026', 'master2026'];
const DEFAULT_STAGE_PASSCODES = ['stage2026', 'stage', 'noverastage'];
const DEFAULT_JUDGE_SHARED_PASSCODES = ['judge2026', 'novera'];

const DEFAULT_JUDGES: JudgeProfile[] = [
  { id: 'judge_mayuri', name: 'Judge Mayuri', title: "Official Runway Judge · NOVERA '26", code: 'mayuri' },
  { id: 'judge_kalpani', name: 'Judge Kalpani', title: "Official Runway Judge · NOVERA '26", code: 'kalpani' },
  { id: 'judge_piyumi', name: 'Judge Piyumi', title: "Official Runway Judge · NOVERA '26", code: 'piyumi' },
  { id: 'judge_kalwani', name: 'Judge Kalwani', title: "Official Runway Judge · NOVERA '26", code: 'kalwani' },
  { id: 'judge_devdunu', name: 'Judge Devdunu', title: "Official Runway Judge · NOVERA '26", code: 'devdunu' },
  { id: 'judge_erusha', name: 'Judge Erusha', title: "Official Runway Judge · NOVERA '26", code: 'erusha' },
  { id: 'judge_sachith', name: 'Judge Sachith', title: "Official Runway Judge · NOVERA '26", code: 'sachith' },
  { id: 'judge_dulmi', name: 'Judge Dulmi', title: "Official Runway Judge · NOVERA '26", code: 'dulmi' },
];

function parsePasscodeList(envValue: string | undefined, fallback: string[]): string[] {
  if (!envValue || !envValue.trim()) return fallback;
  return envValue
    .split(',')
    .map((item) => item.trim().toLowerCase())
    .filter(Boolean);
}

function getJudgesFromEnv(): JudgeProfile[] {
  const rawJson = process.env.JUDGE_PASSCODES_JSON;
  if (rawJson && rawJson.trim()) {
    try {
      const parsed = JSON.parse(rawJson);
      if (Array.isArray(parsed) && parsed.length > 0) {
        return parsed;
      }
    } catch {
      // Fallback to default server roster if JSON env is malformed
    }
  }
  return DEFAULT_JUDGES;
}

export async function POST(request: NextRequest) {
  try {
    const body = await request.json();
    const portal = body?.portal;
    const rawPasscode = typeof body?.passcode === 'string' ? body.passcode : '';
    const cleanPass = rawPasscode.trim().toLowerCase();

    if (!cleanPass) {
      return NextResponse.json(
        { authenticated: false, message: 'Passcode is required.' },
        { status: 400 }
      );
    }

    if (portal === 'admin') {
      const masterCodes = parsePasscodeList(
        process.env.ADMIN_MASTER_PASSCODES,
        DEFAULT_MASTER_PASSCODES
      );
      const stageCodes = parsePasscodeList(
        process.env.ADMIN_STAGE_PASSCODES,
        DEFAULT_STAGE_PASSCODES
      );

      if (masterCodes.includes(cleanPass)) {
        return NextResponse.json({ authenticated: true, role: 'master' });
      }
      if (stageCodes.includes(cleanPass)) {
        return NextResponse.json({ authenticated: true, role: 'stage' });
      }

      return NextResponse.json(
        {
          authenticated: false,
          message: 'Invalid Passcode. Please enter your authorized access code.',
        },
        { status: 401 }
      );
    }

    if (portal === 'judge') {
      const judges = getJudgesFromEnv();
      const sharedCodes = parsePasscodeList(
        process.env.JUDGE_SHARED_PASSCODES,
        DEFAULT_JUDGE_SHARED_PASSCODES
      );

      const matchedJudge = judges.find(
        (j) =>
          j.code.toLowerCase() === cleanPass ||
          j.name.toLowerCase().includes(cleanPass)
      );

      const resolvedJudge =
        matchedJudge || (sharedCodes.includes(cleanPass) ? judges[0] : null);

      if (resolvedJudge) {
        return NextResponse.json({
          authenticated: true,
          judge: {
            id: resolvedJudge.id,
            name: resolvedJudge.name,
            title: resolvedJudge.title,
          },
        });
      }

      return NextResponse.json(
        {
          authenticated: false,
          message: 'Invalid Judge Passcode. Please enter your authorized name.',
        },
        { status: 401 }
      );
    }

    return NextResponse.json(
      { authenticated: false, message: 'Invalid portal type.' },
      { status: 400 }
    );
  } catch {
    return NextResponse.json(
      { authenticated: false, message: 'Unable to process authentication request.' },
      { status: 400 }
    );
  }
}
