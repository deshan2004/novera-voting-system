import { NextRequest, NextResponse } from 'next/server';

interface JudgeProfile {
  id: string;
  name: string;
  title: string;
  code: string;
}

function parsePasscodeList(envValue: string | undefined): string[] {
  if (!envValue || !envValue.trim()) return [];
  return envValue
    .split(',')
    .map((item) => item.trim().toLowerCase())
    .filter(Boolean);
}

function getJudgesFromEnv(): JudgeProfile[] {
  const rawJson = process.env.JUDGE_PASSCODES_JSON;
  if (!rawJson || !rawJson.trim()) return [];
  try {
    const parsed = JSON.parse(rawJson);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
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
      const masterCodes = parsePasscodeList(process.env.ADMIN_MASTER_PASSCODES);
      const stageCodes = parsePasscodeList(process.env.ADMIN_STAGE_PASSCODES);

      if (masterCodes.length === 0 && stageCodes.length === 0) {
        return NextResponse.json(
          { authenticated: false, message: 'Admin authentication is not configured on the server.' },
          { status: 500 }
        );
      }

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
      const sharedCodes = parsePasscodeList(process.env.JUDGE_SHARED_PASSCODES);

      if (judges.length === 0 && sharedCodes.length === 0) {
        return NextResponse.json(
          { authenticated: false, message: 'Judge authentication is not configured on the server.' },
          { status: 500 }
        );
      }

      const matchedJudge = judges.find(
        (j) =>
          j.code.toLowerCase() === cleanPass ||
          j.name.toLowerCase().includes(cleanPass)
      );

      const resolvedJudge =
        matchedJudge || (sharedCodes.includes(cleanPass) ? judges[0] || {
          id: 'judge_guest',
          name: 'Official Judge',
          title: "Official Runway Judge · NOVERA '26",
        } : null);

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
