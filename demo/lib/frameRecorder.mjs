import { spawn } from 'node:child_process';
import { once } from 'node:events';

// Frames are captured one by one and piped to ffmpeg, so every animation is perfectly smooth
// no matter how long each screenshot takes.
export class FrameRecorder {
  constructor(ffmpegPath, outputVideoPath, framesPerSecond) {
    this.framesPerSecond = framesPerSecond;
    this.recordedFrameCount = 0;
    this.ffmpegProcess = spawn(ffmpegPath, buildFfmpegArguments(outputVideoPath, framesPerSecond), {
      stdio: ['pipe', 'ignore', 'inherit'],
    });
  }

  async writeFrame(jpegFrame) {
    this.recordedFrameCount++;
    const acceptedWithoutBuffering = this.ffmpegProcess.stdin.write(jpegFrame);
    if (!acceptedWithoutBuffering) {
      await once(this.ffmpegProcess.stdin, 'drain');
    }
  }

  recordedSeconds() {
    return this.recordedFrameCount / this.framesPerSecond;
  }

  async finish() {
    this.ffmpegProcess.stdin.end();
    const [exitCode] = await once(this.ffmpegProcess, 'exit');
    if (exitCode !== 0) {
      throw new Error(`ffmpeg finished with exit code ${exitCode}`);
    }
  }
}

function buildFfmpegArguments(outputVideoPath, framesPerSecond) {
  return [
    '-y',
    '-loglevel', 'error',
    '-f', 'image2pipe',
    '-framerate', String(framesPerSecond),
    '-c:v', 'mjpeg',
    '-i', '-',
    // JPEG frames are full-range; convert to the standard TV range so every player shows the same colors.
    '-vf', 'scale=in_range=pc:out_range=tv,format=yuv420p',
    '-c:v', 'libx264',
    '-preset', 'slow',
    '-crf', '18',
    '-pix_fmt', 'yuv420p',
    '-color_range', 'tv',
    '-r', String(framesPerSecond),
    '-movflags', '+faststart',
    outputVideoPath,
  ];
}
