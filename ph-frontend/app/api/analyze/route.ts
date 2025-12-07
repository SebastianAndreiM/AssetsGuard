import { NextResponse } from "next/server"
import { spawn } from "child_process"

export async function GET(req: Request) {
    const { searchParams } = new URL(req.url)
    const keyword = searchParams.get("keyword")

    if (!keyword) {
        return NextResponse.json({ error: "Missing ?keyword=" }, { status: 400 })
    }

    try {
        const result = await runPython(keyword)
        return NextResponse.json(result)
    } catch (err: any) {
        return NextResponse.json({ error: err.message }, { status: 500 })
    }
}

function runPython(keyword: string): Promise<any> {
    return new Promise((resolve, reject) => {
        const py = spawn("python", ["script.py", keyword]) // script.py must accept argv[1]

        let output = ""
        let error = ""

        py.stdout.on("data", (data) => {
            output += data.toString()
        })

        py.stderr.on("data", (data) => {
            error += data.toString()
        })

        py.on("close", () => {
            if (error) return reject(new Error(error))

            try {
                const json = JSON.parse(output)
                resolve(json)
            } catch (e) {
                reject(new Error("Invalid JSON from Python: " + output))
            }
        })
    })
}