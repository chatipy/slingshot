
/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
*/

import React, { useEffect, useRef, useState, useCallback } from 'react';
import { Point, Bubble, Particle, BubbleColor, Firefly, FlyingBird } from '../types';
import { Trophy, Sparkles, ChevronRight, RotateCcw, AlertTriangle, Volume2, VolumeX, Medal, ArrowDownCircle, MousePointer2, Zap, Play, Info, Target, Music, ShieldAlert, Bomb, Mountain } from 'lucide-react';

const GRID_COLS = 12;
const GRID_ROWS = 14;
const SLINGSHOT_BOTTOM_OFFSET = 180;
const DANGER_ROW_LIMIT = 9;

const MAX_DRAG_DIST = 180;
const MIN_FORCE_MULT = 0.15;
const MAX_FORCE_MULT = 0.45;

const COLOR_CONFIG: Record<BubbleColor, { hex: string, points: number, label: string, birdName: string }> = {
  red:    { hex: '#ef5350', points: 100, label: 'Red',    birdName: 'Cardinal' },
  blue:   { hex: '#42a5f5', points: 150, label: 'Blue',   birdName: 'Blue Jay' },
  green:  { hex: '#66bb6a', points: 200, label: 'Green',  birdName: 'Parrot' },
  yellow: { hex: '#ffee58', points: 250, label: 'Yellow', birdName: 'Canary' },
  purple: { hex: '#ab47bc', points: 300, label: 'Purple', birdName: 'Martin' },
  orange: { hex: '#ffa726', points: 500, label: 'Orange', birdName: 'Oriole' }
};

const COLOR_KEYS: BubbleColor[] = ['red', 'blue', 'green', 'yellow', 'purple', 'orange'];

const adjustColor = (color: string, amount: number) => {
    const hex = color.replace('#', '');
    const r = Math.max(0, Math.min(255, parseInt(hex.substring(0, 2), 16) + amount));
    const g = Math.max(0, Math.min(255, parseInt(hex.substring(2, 4), 16) + amount));
    const b = Math.max(0, Math.min(255, parseInt(hex.substring(4, 6), 16) + amount));
    const componentToHex = (c: number) => {
        const hex = c.toString(16);
        return hex.length === 1 ? "0" + hex : hex;
    };
    return "#" + componentToHex(r) + componentToHex(g) + componentToHex(b);
};

const BirdRescue: React.FC = () => {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const heroCanvasRef = useRef<HTMLCanvasElement>(null);
  const bg3DCanvasRef = useRef<HTMLCanvasElement>(null);
  const heroImageCanvasRef = useRef<HTMLCanvasElement>(null);
  const gameContainerRef = useRef<HTMLDivElement>(null);
  const audioCtxRef = useRef<AudioContext | null>(null);
  
  const [bubbleRadius, setBubbleRadius] = useState(24);
  const [topOffset, setTopOffset] = useState(140);
  
  const ballPos = useRef<Point>({ x: 0, y: 0 });
  const ballVel = useRef<Point>({ x: 0, y: 0 });
  const anchorPos = useRef<Point>({ x: 0, y: 0 });
  const isDragging = useRef<boolean>(false);
  const isFlying = useRef<boolean>(false);
  const flightStartTime = useRef<number>(0);
  const bubbles = useRef<Bubble[]>([]);
  const particles = useRef<Particle[]>([]);
  const fireflies = useRef<Firefly[]>([]);
  const flyingBirds = useRef<FlyingBird[]>([]);
  const scoreRef = useRef<number>(0);
  const chorusIntensity = useRef<number>(0);
  
  const mousePos = useRef<Point>({ x: 0, y: 0 });
  const lastTensionRef = useRef<number>(0);
  const selectedColorRef = useRef<BubbleColor>('red');

  const bandSnapRef = useRef<number>(0);
  const frameRecoilRef = useRef<number>(0);

  const [score, setScore] = useState(0);
  const [highScore, setHighScore] = useState(0);
  const [level, setLevel] = useState(1);
  const [gameState, setGameState] = useState<'landing' | 'playing' | 'cleared' | 'gameover'>('landing');
  const [selectedColor, setSelectedColor] = useState<BubbleColor>('red');
  const [availableColors, setAvailableColors] = useState<BubbleColor[]>([]);
  const [soundEnabled, setSoundEnabled] = useState(false);
  const [shotsUntilWave, setShotsUntilWave] = useState(6);

  useEffect(() => {
    const savedHighScore = localStorage.getItem('birdRescueHighScore');
    if (savedHighScore) setHighScore(parseInt(savedHighScore, 10));
    
    const f: Firefly[] = [];
    for(let i=0; i<40; i++) {
        f.push({
            x: Math.random() * 2000,
            y: Math.random() * 2000,
            vx: (Math.random() - 0.5) * 0.4,
            vy: (Math.random() - 0.5) * 0.4,
            size: 1 + Math.random() * 2.5,
            phase: Math.random() * Math.PI * 2
        });
    }
    fireflies.current = f;
  }, []);

  useEffect(() => {
    if (score > highScore) {
      setHighScore(score);
      localStorage.setItem('birdRescueHighScore', score.toString());
    }
  }, [score, highScore]);

  useEffect(() => { selectedColorRef.current = selectedColor; }, [selectedColor]);

  // Landing Page 3D Background Scene
  useEffect(() => {
    if (gameState !== 'landing' || !bg3DCanvasRef.current) return;
    const canvas = bg3DCanvasRef.current;
    const ctx = canvas.getContext('2d')!;
    let frameId: number;

    const resize = () => {
        canvas.width = window.innerWidth;
        canvas.height = window.innerHeight;
    };
    window.addEventListener('resize', resize);
    resize();

    const terrainPoints: {x: number, y: number, z: number}[] = [];
    for(let i = 0; i < 40; i++) {
        terrainPoints.push({
            x: (Math.random() - 0.5) * 10,
            y: Math.random() * 5,
            z: Math.random() * 10
        });
    }

    const render = (time: number) => {
      ctx.clearRect(0, 0, canvas.width, canvas.height);
      const cx = canvas.width / 2;
      const cy = canvas.height * 0.6;
      const rotation = time / 4000;
      const fov = 400;

      ctx.save();
      ctx.strokeStyle = 'rgba(129, 199, 132, 0.15)';
      ctx.lineWidth = 1;

      terrainPoints.forEach((p, i) => {
          const cosR = Math.cos(rotation);
          const sinR = Math.sin(rotation);
          const tx = p.x * cosR - p.z * sinR;
          const tz = p.x * sinR + p.z * cosR + 6;
          const zDepth = tz * 100;
          if (fov + zDepth <= 0) return;
          const scale = fov / (fov + zDepth);
          if (scale <= 0) return;
          const x2d = cx + tx * scale * 500;
          const y2d = cy - (p.y - 2) * scale * 500;
          ctx.beginPath();
          ctx.arc(x2d, y2d, Math.max(0.1, 3 * scale), 0, Math.PI * 2);
          ctx.fillStyle = `rgba(129, 199, 132, ${Math.min(1, scale * 0.5)})`;
          ctx.fill();
          const next = terrainPoints[(i + 1) % terrainPoints.length];
          const ntx = next.x * cosR - next.z * sinR;
          const ntz = next.x * sinR + next.z * cosR + 6;
          const nzDepth = ntz * 100;
          if (fov + nzDepth > 0) {
              const nscale = fov / (fov + nzDepth);
              if (nscale > 0) {
                  const nx2d = cx + ntx * nscale * 500;
                  const ny2d = cy - (next.y - 2) * nscale * 500;
                  ctx.beginPath();
                  ctx.moveTo(x2d, y2d);
                  ctx.lineTo(nx2d, ny2d);
                  ctx.stroke();
              }
          }
      });
      ctx.restore();
      frameId = requestAnimationFrame(render);
    };
    frameId = requestAnimationFrame(render);
    return () => {
        cancelAnimationFrame(frameId);
        window.removeEventListener('resize', resize);
    };
  }, [gameState]);

  // Hero section 3D Gemstone Animation
  useEffect(() => {
    if (gameState !== 'landing' || !heroCanvasRef.current) return;
    const canvas = heroCanvasRef.current;
    const ctx = canvas.getContext('2d')!;
    let frameId: number;

    const render = (time: number) => {
      ctx.clearRect(0, 0, canvas.width, canvas.height);
      const cx = canvas.width / 2;
      const cy = canvas.height / 2;
      const baseColor = COLOR_CONFIG.blue.hex;
      const r = 45;

      ctx.save();
      ctx.translate(cx, cy + Math.sin(time / 800) * 12);
      ctx.rotate(time / 1200);
      for(let j = 4; j > 0; j--) {
          ctx.save();
          ctx.scale(1 + j * 0.25, 1 + j * 0.25);
          ctx.globalAlpha = 0.08 / j;
          ctx.shadowBlur = 50;
          ctx.shadowColor = baseColor;
          ctx.beginPath();
          for (let i = 0; i < 6; i++) {
              const ang = (i * Math.PI * 2) / 6;
              ctx.lineTo(Math.cos(ang) * r, Math.sin(ang) * r);
          }
          ctx.closePath();
          ctx.fillStyle = baseColor;
          ctx.fill();
          ctx.restore();
      }
      ctx.beginPath();
      for (let i = 0; i < 6; i++) {
          const ang = (i * Math.PI * 2) / 6;
          ctx.lineTo(Math.cos(ang) * r, Math.sin(ang) * r);
      }
      ctx.closePath();
      const grad = ctx.createRadialGradient(0, 0, 0, 0, 0, r);
      grad.addColorStop(0, '#ffffff');
      grad.addColorStop(0.3, baseColor);
      grad.addColorStop(1, adjustColor(baseColor, -100));
      ctx.fillStyle = grad;
      ctx.fill();
      ctx.strokeStyle = 'rgba(255,255,255,0.7)';
      ctx.lineWidth = 2;
      ctx.stroke();
      for (let i = 0; i < 6; i++) {
          const ang = (i * Math.PI * 2) / 6;
          ctx.beginPath();
          ctx.moveTo(0, 0);
          ctx.lineTo(Math.cos(ang) * r, Math.sin(ang) * r);
          ctx.strokeStyle = 'rgba(255,255,255,0.2)';
          ctx.stroke();
      }
      ctx.restore();
      frameId = requestAnimationFrame(render);
    };
    frameId = requestAnimationFrame(render);
    return () => cancelAnimationFrame(frameId);
  }, [gameState]);

  const playBirdSound = useCallback((species: 'cardinal' | 'sparrow' | 'woodpecker' | 'warbler' | 'robin', volumeScale = 1) => {
    if (!soundEnabled || !audioCtxRef.current) return;
    const ctx = audioCtxRef.current;
    if (ctx.state === 'suspended') return;
    const now = ctx.currentTime;
    const playTone = (freq: number, start: number, duration: number, slide = 0, gainVal = 0.05) => {
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = 'sine';
        osc.frequency.setValueAtTime(freq, start);
        if (slide !== 0) osc.frequency.exponentialRampToValueAtTime(freq + slide, start + duration);
        gain.gain.setValueAtTime(0, start);
        gain.gain.linearRampToValueAtTime(gainVal * volumeScale, start + duration * 0.2);
        gain.gain.exponentialRampToValueAtTime(0.001, start + duration);
        osc.connect(gain); gain.connect(ctx.destination);
        osc.start(start); osc.stop(start + duration);
    };
    switch(species) {
        case 'cardinal': playTone(1200, now, 0.2, 400); playTone(1400, now + 0.3, 0.2, -400); break;
        case 'sparrow': playTone(2800, now, 0.08, 0, 0.03); playTone(2800, now + 0.12, 0.08, 0, 0.03); break;
        case 'woodpecker': for(let i=0; i<6; i++) playTone(400, now + i * 0.05, 0.03, 0, 0.08); break;
        case 'warbler': for(let i=0; i<4; i++) playTone(1800 + i * 200, now + i * 0.08, 0.06, 100); break;
        case 'robin': playTone(1100, now, 0.15, 200); playTone(1300, now + 0.2, 0.1, 100); playTone(1200, now + 0.4, 0.2, -300); break;
    }
  }, [soundEnabled]);

  const playAmbientChirp = useCallback(() => {
    const hour = new Date().getHours();
    const isNight = hour < 6 || hour > 20;
    const speciesList: ('cardinal' | 'sparrow' | 'woodpecker' | 'warbler' | 'robin')[] = 
        isNight ? ['woodpecker', 'robin'] : ['cardinal', 'sparrow', 'warbler', 'robin'];
    const picked = speciesList[Math.floor(Math.random() * speciesList.length)];
    const volume = 0.5 + chorusIntensity.current * 0.5;
    playBirdSound(picked, volume);
  }, [playBirdSound]);

  const playOwlHoot = useCallback(() => {
    if (!soundEnabled || !audioCtxRef.current) return;
    const ctx = audioCtxRef.current;
    if (ctx.state === 'suspended') return;
    const now = ctx.currentTime;
    const hoot = (startTime: number) => {
      const hootOsc = ctx.createOscillator();
      const hootGain = ctx.createGain();
      hootOsc.type = 'sine';
      hootOsc.frequency.setValueAtTime(220, startTime);
      hootOsc.frequency.exponentialRampToValueAtTime(240, startTime + 0.1);
      hootOsc.frequency.exponentialRampToValueAtTime(200, startTime + 0.3);
      hootGain.gain.setValueAtTime(0, startTime);
      hootGain.gain.linearRampToValueAtTime(0.03, startTime + 0.1);
      hootGain.gain.exponentialRampToValueAtTime(0.001, startTime + 0.4);
      hootOsc.connect(hootGain); hootGain.connect(ctx.destination);
      hootOsc.start(startTime); hootOsc.stop(startTime + 0.4);
    };
    hoot(now); hoot(now + 0.5);
  }, [soundEnabled]);

  const playExplosionSound = useCallback(() => {
    if (!soundEnabled || !audioCtxRef.current) return;
    const ctx = audioCtxRef.current;
    const now = ctx.currentTime;
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'sawtooth';
    osc.frequency.setValueAtTime(150, now);
    osc.frequency.exponentialRampToValueAtTime(40, now + 0.3);
    gain.gain.setValueAtTime(0.2, now);
    gain.gain.exponentialRampToValueAtTime(0.001, now + 0.4);
    osc.connect(gain); gain.connect(ctx.destination);
    osc.start(); osc.stop(now + 0.4);
  }, [soundEnabled]);

  useEffect(() => {
    if (!soundEnabled) return;
    const scheduleAmbient = () => {
        const hour = new Date().getHours();
        const isNight = hour < 6 || hour > 20;
        if (isNight && Math.random() > 0.85) playOwlHoot(); else playAmbientChirp();
        chorusIntensity.current = Math.max(0, chorusIntensity.current - 0.1);
        const delay = ( (isNight ? 8000 : 3000) + Math.random() * (isNight ? 8000 : 4000) ) / (1 + chorusIntensity.current * 2);
        ambientTimerRef.current = setTimeout(scheduleAmbient, delay);
    };
    const ambientTimerRef = { current: setTimeout(scheduleAmbient, 2000) };
    return () => clearTimeout(ambientTimerRef.current);
  }, [soundEnabled, playAmbientChirp, playOwlHoot]);

  const initAudio = async () => {
    if (audioCtxRef.current) {
      if (audioCtxRef.current.state === 'suspended') await audioCtxRef.current.resume();
      return;
    }
    try {
      const ctx = new (window.AudioContext || (window as any).webkitAudioContext)();
      audioCtxRef.current = ctx;
      setSoundEnabled(true);
      const bufferSize = ctx.sampleRate * 2;
      const buffer = ctx.createBuffer(1, bufferSize, ctx.sampleRate);
      const data = buffer.getChannelData(0);
      for (let i = 0; i < bufferSize; i++) data[i] = Math.random() * 2 - 1;
      const noise = ctx.createBufferSource();
      noise.buffer = buffer; noise.loop = true;
      const filter = ctx.createBiquadFilter(); filter.type = 'lowpass'; filter.frequency.value = 350;
      const gain = ctx.createGain(); gain.gain.value = 0.015;
      noise.connect(filter); filter.connect(gain); gain.connect(ctx.destination);
      noise.start();
      if (ctx.state === 'suspended') await ctx.resume();
    } catch (e) { console.warn("Audio Context failed:", e); }
  };

  const startGame = () => {
    initAudio();
    setGameState('playing');
    if (canvasRef.current) initGrid(canvasRef.current.width, level, bubbleRadius, topOffset);
  };

  // Fixed: Added nextLevel function to progress game state
  const nextLevel = () => {
    const nextLvl = level + 1;
    setLevel(nextLvl);
    setGameState('playing');
    if (canvasRef.current) {
      initGrid(canvasRef.current.width, nextLvl, bubbleRadius, topOffset);
    }
    playLevelUp();
  };

  // Fixed: Added resetGame function for game over state
  const resetGame = () => {
    scoreRef.current = 0;
    setScore(0);
    setLevel(1);
    setGameState('playing');
    if (canvasRef.current) {
      initGrid(canvasRef.current.width, 1, bubbleRadius, topOffset);
    }
  };

  const playPopSound = () => {
    if (!soundEnabled || !audioCtxRef.current) return;
    const ctx = audioCtxRef.current;
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'sine';
    osc.frequency.setValueAtTime(300 + Math.random() * 300, ctx.currentTime);
    osc.frequency.exponentialRampToValueAtTime(40, ctx.currentTime + 0.15);
    gain.gain.setValueAtTime(0.4, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.15);
    osc.connect(gain); gain.connect(ctx.destination);
    osc.start(); osc.stop(ctx.currentTime + 0.15);
  };

  const playLaunchSound = () => {
    if (!soundEnabled || !audioCtxRef.current) return;
    const ctx = audioCtxRef.current;
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'triangle';
    osc.frequency.setValueAtTime(100, ctx.currentTime);
    osc.frequency.exponentialRampToValueAtTime(800, ctx.currentTime + 0.25);
    gain.gain.setValueAtTime(0.25, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.3);
    osc.connect(gain); gain.connect(ctx.destination);
    osc.start(); osc.stop(ctx.currentTime + 0.3);
  };

  const playPullSwoosh = (intensity: number) => {
    if (!soundEnabled || !audioCtxRef.current || intensity < 0.1) return;
    const ctx = audioCtxRef.current;
    const noiseBuffer = ctx.createBuffer(1, ctx.sampleRate * 0.1, ctx.sampleRate);
    const output = noiseBuffer.getChannelData(0);
    for (let i = 0; i < noiseBuffer.length; i++) output[i] = Math.random() * 2 - 1;
    const noise = ctx.createBufferSource(); noise.buffer = noiseBuffer;
    const filter = ctx.createBiquadFilter(); filter.type = 'bandpass'; filter.frequency.setValueAtTime(300 + intensity * 1500, ctx.currentTime);
    const gain = ctx.createGain(); gain.gain.setValueAtTime(intensity * 0.08, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.15);
    noise.connect(filter); filter.connect(gain); gain.connect(ctx.destination);
    noise.start();
  };

  const playRescueChirp = () => {
    chorusIntensity.current = Math.min(1.0, chorusIntensity.current + 0.3);
    playBirdSound('warbler', 1.2);
    setTimeout(() => playBirdSound('robin', 0.8), 200);
  };

  const playLevelUp = () => {
    if (!soundEnabled || !audioCtxRef.current) return;
    const ctx = audioCtxRef.current;
    const now = ctx.currentTime;
    [523.25, 659.25, 783.99, 1046.50].forEach((f, i) => {
        const osc = ctx.createOscillator(); const g = ctx.createGain(); osc.type = 'square';
        osc.frequency.setValueAtTime(f, now + i * 0.1); g.gain.setValueAtTime(0.05, now + i * 0.1);
        g.gain.exponentialRampToValueAtTime(0.001, now + i * 0.1 + 0.4); osc.connect(g); g.connect(ctx.destination);
        osc.start(now + i * 0.1); osc.stop(now + i * 0.1 + 0.4);
    });
    chorusIntensity.current = 1.0;
  };
  
  const getBubblePos = useCallback((row: number, col: number, width: number, radius: number, offset: number) => {
    const rowHeight = radius * 2.2;
    const xOffset = (width - (GRID_COLS * radius * 2)) / 2 + radius;
    const isOdd = row % 2 !== 0;
    const x = xOffset + col * (radius * 2) + (isOdd ? radius : 0);
    const y = radius + offset + row * rowHeight;
    return { x, y };
  }, []);

  const updateAvailableColors = useCallback(() => {
    const activeColors = new Set<BubbleColor>();
    bubbles.current.forEach(b => { if (b.active && b.type === 'normal') activeColors.add(b.color); });
    setAvailableColors(Array.from(activeColors));
    if (!activeColors.has(selectedColorRef.current) && activeColors.size > 0) {
        setSelectedColor(Array.from(activeColors)[0]);
    }
  }, []);

  const initGrid = useCallback((width: number, currentLevel: number, radius: number, offset: number) => {
    const newBubbles: Bubble[] = [];
    const speciesCount = Math.min(3 + Math.floor(currentLevel / 3), COLOR_KEYS.length);
    const activeSpecies = COLOR_KEYS.slice(0, speciesCount);
    const rows = Math.min(4 + Math.floor(currentLevel / 2), 8);
    
    for (let r = 0; r < rows; r++) { 
      const colsInRow = (r % 2 !== 0 ? GRID_COLS - 1 : GRID_COLS);
      for (let c = 0; c < colsInRow; c++) {
        let shouldPlace = true;
        let type: 'normal' | 'stone' | 'bomb' = 'normal';
        
        // Pattern logic based on level
        if (currentLevel % 3 === 0) {
            // Diamond or Central pattern
            shouldPlace = Math.abs(c - (colsInRow/2)) + Math.abs(r - 2) < 4;
        } else if (currentLevel % 2 === 0) {
            // Zig-zag pattern
            shouldPlace = (c + r) % 2 === 0;
        } else {
            // Dense pattern
            shouldPlace = r < (currentLevel < 5 ? 3 : 5);
        }

        // Introduction of Stones (Unmatchable) starting at Level 4
        if (shouldPlace && currentLevel >= 4 && Math.random() < 0.08) {
            type = 'stone';
        }
        
        // Introduction of Bombs starting at Level 6
        if (shouldPlace && type === 'normal' && currentLevel >= 6 && Math.random() < 0.04) {
            type = 'bomb';
        }

        if (shouldPlace) {
            const { x, y } = getBubblePos(r, c, width, radius, offset);
            newBubbles.push({ 
                id: `${r}-${c}-${Date.now()}-${Math.random()}`, 
                row: r, 
                col: c, 
                x, 
                y, 
                color: activeSpecies[Math.floor(Math.random() * activeSpecies.length)], 
                active: true,
                type
            });
        }
      }
    }
    bubbles.current = newBubbles;
    updateAvailableColors();
    setShotsUntilWave(Math.max(3, 7 - Math.floor(currentLevel / 4)));
  }, [getBubblePos, updateAvailableColors]);

  const shiftBoardDown = useCallback(() => {
    if (canvasRef.current) {
        const width = canvasRef.current.width;
        bubbles.current.forEach(b => {
            b.row += 1;
            const p = getBubblePos(b.row, b.col, width, bubbleRadius, topOffset);
            b.x = p.x; b.y = p.y;
        });
        const speciesCount = Math.min(3 + Math.floor(level / 3), COLOR_KEYS.length);
        const activeSpecies = COLOR_KEYS.slice(0, speciesCount);
        for (let c = 0; c < GRID_COLS; c++) {
            if (Math.random() > 0.15) {
                const { x, y } = getBubblePos(0, c, width, bubbleRadius, topOffset);
                bubbles.current.push({ 
                    id: `new-${c}-${Date.now()}-${Math.random()}`, 
                    row: 0, 
                    col: c, 
                    x, 
                    y, 
                    color: activeSpecies[Math.floor(Math.random() * activeSpecies.length)], 
                    active: true,
                    type: Math.random() < 0.05 && level >= 4 ? 'stone' : 'normal'
                });
            }
        }
        if (bubbles.current.some(b => b.active && b.row >= DANGER_ROW_LIMIT)) setGameState('gameover');
        updateAvailableColors();
    }
  }, [bubbleRadius, topOffset, level, getBubblePos, updateAvailableColors]);

  const explodeBomb = (bombBubble: Bubble) => {
    playExplosionSound();
    const radius = bubbleRadius * 3;
    createFeatherExplosion(bombBubble.x, bombBubble.y, '#ffffff');
    createFeatherExplosion(bombBubble.x, bombBubble.y, '#ff9800');
    
    bubbles.current.forEach(b => {
        if (b.active) {
            const d = Math.sqrt(Math.pow(b.x - bombBubble.x, 2) + Math.pow(b.y - bombBubble.y, 2));
            if (d < radius) {
                b.active = false;
                if (b.type === 'normal') {
                    createRescueFlightAnimation(b.x, b.y, b.color);
                    scoreRef.current += COLOR_CONFIG[b.color].points;
                } else {
                    createFeatherExplosion(b.x, b.y, '#9e9e9e');
                }
            }
        }
    });
    setScore(scoreRef.current);
    if (!bubbles.current.some(b => b.active && b.type === 'normal')) setGameState('cleared');
  };

  const checkMatches = (startBubble: Bubble) => {
    if (startBubble.type === 'bomb') {
        explodeBomb(startBubble);
        return true;
    }
    if (startBubble.type === 'stone') return false;

    const toCheck = [startBubble], visited = new Set<string>(), matches: Bubble[] = [], targetColor = startBubble.color;
    while (toCheck.length > 0) {
      const current = toCheck.pop()!;
      if (visited.has(current.id)) continue;
      visited.add(current.id);
      if (current.active && current.type === 'normal' && current.color === targetColor) {
        matches.push(current);
        const neighbors = bubbles.current.filter(b => b.active && !visited.has(b.id) && isNeighbor(current, b));
        toCheck.push(...neighbors);
      }
    }

    if (matches.length >= 3) {
      matches.forEach(b => { 
        b.active = false; createFeatherExplosion(b.x, b.y, COLOR_CONFIG[b.color].hex); createRescueFlightAnimation(b.x, b.y, b.color);
        scoreRef.current += COLOR_CONFIG[b.color].points; playPopSound(); 
      });
      setScore(scoreRef.current); playRescueChirp();
      
      // Clean up floating clusters after pop
      setTimeout(removeDisconnectedBubbles, 50);

      if (!bubbles.current.some(b => b.active && b.type === 'normal')) setGameState('cleared');
      return true;
    }
    return false;
  };

  const removeDisconnectedBubbles = () => {
    const connectedToCeiling = new Set<string>();
    const ceilingBubbles = bubbles.current.filter(b => b.active && b.row === 0);
    const toVisit = [...ceilingBubbles];
    
    while (toVisit.length > 0) {
        const curr = toVisit.pop()!;
        if (connectedToCeiling.has(curr.id)) continue;
        connectedToCeiling.add(curr.id);
        const neighbors = bubbles.current.filter(b => b.active && !connectedToCeiling.has(b.id) && isNeighbor(curr, b));
        toVisit.push(...neighbors);
    }

    bubbles.current.forEach(b => {
        if (b.active && !connectedToCeiling.has(b.id)) {
            b.active = false;
            if (b.type === 'normal') {
                createRescueFlightAnimation(b.x, b.y, b.color);
                scoreRef.current += Math.floor(COLOR_CONFIG[b.color].points * 1.5);
            } else {
                createFeatherExplosion(b.x, b.y, '#9e9e9e');
            }
        }
    });
    setScore(scoreRef.current);
    if (!bubbles.current.some(b => b.active && b.type === 'normal')) setGameState('cleared');
  };

  const isNeighbor = (a: Bubble, b: Bubble) => {
    const dr = b.row - a.row, dc = b.col - a.col;
    if (Math.abs(dr) > 1) return false;
    return dr === 0 ? Math.abs(dc) === 1 : (a.row % 2 !== 0 ? (dc === 0 || dc === 1) : (dc === -1 || dc === 0));
  };

  const drawProjectile = (ctx: CanvasRenderingContext2D, x: number, y: number, radius: number, colorKey: BubbleColor, glow: boolean = false) => {
    const config = COLOR_CONFIG[colorKey];
    const baseColor = config.hex;
    const time = performance.now() / 1000;
    const r = radius * 0.85;
    ctx.save();
    if (glow) { ctx.shadowBlur = 20; ctx.shadowColor = baseColor; }
    ctx.translate(x, y); ctx.rotate(time * 2);
    ctx.beginPath();
    for (let i = 0; i < 6; i++) {
        const ang = (i * Math.PI * 2) / 6;
        const px = Math.cos(ang) * r;
        const py = Math.sin(ang) * r;
        if (i === 0) ctx.moveTo(px, py); else ctx.lineTo(px, py);
    }
    ctx.closePath();
    const grad = ctx.createRadialGradient(0, 0, 0, 0, 0, r);
    grad.addColorStop(0, 'white'); grad.addColorStop(0.3, baseColor); grad.addColorStop(1, adjustColor(baseColor, -60));
    ctx.fillStyle = grad; ctx.fill();
    ctx.strokeStyle = 'rgba(255,255,255,0.4)'; ctx.lineWidth = 1; ctx.stroke();
    ctx.fillStyle = 'white'; ctx.beginPath(); ctx.arc(r * 0.3, -r * 0.3, r * 0.15, 0, Math.PI * 2); ctx.fill();
    ctx.restore();
  };

  const drawSlingshot3D = (
    ctx: CanvasRenderingContext2D,
    time: number,
    tensionVal: number,
    baseRecoilY: number,
    isDraggingNow: boolean,
    isFlyingNow: boolean,
  ) => {
    const anchor = anchorPos.current;
    const pouch = ballPos.current;
    const lean = isDraggingNow ? (mousePos.current.x - anchor.x) * 0.05 : 0;

    const forkSpread = 62;
    const forkLift = 66;
    const gripDrop = 120;

    const leftFork = { x: anchor.x - forkSpread + lean * 0.6, y: anchor.y - forkLift + baseRecoilY };
    const rightFork = { x: anchor.x + forkSpread + lean * 0.6, y: anchor.y - forkLift + baseRecoilY };
    const leftMid = { x: anchor.x - 28 + lean, y: anchor.y - 2 };
    const rightMid = { x: anchor.x + 28 + lean, y: anchor.y - 2 };
    const leftGrip = { x: anchor.x - 38 + lean, y: anchor.y + gripDrop };
    const rightGrip = { x: anchor.x + 38 + lean, y: anchor.y + gripDrop };

    // Ground shadow for depth
    ctx.save();
    ctx.globalAlpha = 0.35;
    ctx.fillStyle = '#000000';
    ctx.beginPath();
    ctx.ellipse(anchor.x + lean * 0.2, anchor.y + gripDrop + 18 + baseRecoilY, 78, 22, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();

    const drawArm = (p0: Point, p1: Point, p2: Point) => {
      // Back shadow pass
      ctx.save();
      ctx.lineCap = 'round';
      ctx.lineJoin = 'round';
      ctx.translate(0, baseRecoilY);
      ctx.strokeStyle = 'rgba(0,0,0,0.55)';
      ctx.lineWidth = 26;
      ctx.beginPath();
      ctx.moveTo(p0.x + 4, p0.y + 6);
      ctx.lineTo(p1.x + 4, p1.y + 6);
      ctx.lineTo(p2.x + 4, p2.y + 6);
      ctx.stroke();
      ctx.restore();

      // Main wood body (fake cylinder via horizontal gradient)
      const g = ctx.createLinearGradient(p2.x - 40, 0, p2.x + 40, 0);
      g.addColorStop(0, '#2a1610');
      g.addColorStop(0.35, '#6d3f2f');
      g.addColorStop(0.65, '#4b291e');
      g.addColorStop(1, '#24120c');

      ctx.save();
      ctx.lineCap = 'round';
      ctx.lineJoin = 'round';
      ctx.translate(0, baseRecoilY);
      ctx.strokeStyle = g;
      ctx.lineWidth = 22;
      ctx.beginPath();
      ctx.moveTo(p0.x, p0.y);
      ctx.lineTo(p1.x, p1.y);
      ctx.lineTo(p2.x, p2.y);
      ctx.stroke();

      // Specular highlight
      ctx.globalAlpha = 0.55;
      ctx.strokeStyle = 'rgba(255,255,255,0.25)';
      ctx.lineWidth = 6;
      ctx.beginPath();
      ctx.moveTo(p0.x - 3, p0.y - 3);
      ctx.lineTo(p1.x - 2, p1.y - 3);
      ctx.lineTo(p2.x - 2, p2.y - 3);
      ctx.stroke();
      ctx.restore();

      // Subtle grain lines
      ctx.save();
      ctx.translate(0, baseRecoilY);
      ctx.strokeStyle = 'rgba(0,0,0,0.18)';
      ctx.lineWidth = 1;
      for (let i = 0; i < 3; i++) {
        const t = 0.25 + i * 0.22;
        const gx = p1.x * (1 - t) + p2.x * t;
        const gy = p1.y * (1 - t) + p2.y * t;
        ctx.beginPath();
        ctx.moveTo(gx - 10, gy - 2);
        ctx.quadraticCurveTo(gx + 10, gy + 4, gx + 24, gy - 1);
        ctx.stroke();
      }
      ctx.restore();
    };

    const bandWidth = 10 - tensionVal * 5;
    const bandShadowWidth = bandWidth + 3;

    const drawBand = (fork: Point, isLeft: boolean) => {
      const snap = bandSnapRef.current;
      const wobble = snap > 0 ? Math.sin(time * 0.1) * snap * 55 : 0;
      const mid = {
        x: anchor.x + (isLeft ? -18 : 18),
        y: anchor.y - 70 + wobble + baseRecoilY,
      };

      const end = !isFlyingNow ? pouch : fork;

      // Shadow band
      ctx.save();
      ctx.lineCap = 'round';
      ctx.strokeStyle = 'rgba(0,0,0,0.55)';
      ctx.lineWidth = bandShadowWidth;
      ctx.beginPath();
      ctx.moveTo(fork.x, fork.y);
      if (!isFlyingNow) {
        ctx.quadraticCurveTo(mid.x, mid.y, end.x, end.y);
      } else {
        ctx.quadraticCurveTo(mid.x, mid.y, fork.x, fork.y);
      }
      ctx.stroke();
      ctx.restore();

      // Main band
      const bg = ctx.createLinearGradient(fork.x, fork.y, end.x, end.y);
      bg.addColorStop(0, '#151515');
      bg.addColorStop(0.5, '#2a2a2a');
      bg.addColorStop(1, '#0e0e0e');

      ctx.save();
      ctx.lineCap = 'round';
      ctx.strokeStyle = bg;
      ctx.lineWidth = bandWidth;
      ctx.beginPath();
      ctx.moveTo(fork.x, fork.y);
      if (!isFlyingNow) {
        ctx.quadraticCurveTo(mid.x, mid.y, end.x, end.y);
      } else {
        ctx.quadraticCurveTo(mid.x, mid.y, fork.x, fork.y);
      }
      ctx.stroke();

      // Band edge highlight
      ctx.globalAlpha = 0.45;
      ctx.strokeStyle = 'rgba(255,255,255,0.18)';
      ctx.lineWidth = Math.max(1, bandWidth - 6);
      ctx.beginPath();
      ctx.moveTo(fork.x - (isLeft ? -1 : 1), fork.y - 1);
      if (!isFlyingNow) {
        ctx.quadraticCurveTo(mid.x, mid.y - 2, end.x, end.y - 1);
      } else {
        ctx.quadraticCurveTo(mid.x, mid.y - 2, fork.x, fork.y - 1);
      }
      ctx.stroke();
      ctx.restore();
    };

    // Draw order: back frame shadow -> bands -> pouch -> front frame highlight
    drawArm(leftGrip, leftMid, leftFork);
    drawArm(rightGrip, rightMid, rightFork);

    // Fork wraps (little caps)
    const drawForkWrap = (p: Point) => {
      ctx.save();
      ctx.fillStyle = '#1d1d1d';
      ctx.beginPath();
      ctx.arc(p.x, p.y, 9, 0, Math.PI * 2);
      ctx.fill();
      ctx.globalAlpha = 0.6;
      ctx.fillStyle = 'rgba(255,255,255,0.18)';
      ctx.beginPath();
      ctx.arc(p.x - 3, p.y - 3, 3.5, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    };
    drawForkWrap(leftFork);
    drawForkWrap(rightFork);

    // Bands (don’t show stretched bands while projectile is flying unless snapping)
    if (!isFlyingNow) {
      drawBand(rightFork, false);
      drawBand(leftFork, true);
    } else if (bandSnapRef.current > 0) {
      drawBand(rightFork, false);
      drawBand(leftFork, true);
      bandSnapRef.current *= 0.88;
    }

    if (!isFlyingNow || isDraggingNow) {
      // Leather pouch
      const a = Math.atan2(pouch.y - anchor.y, pouch.x - anchor.x);
      ctx.save();
      ctx.translate(pouch.x, pouch.y);
      ctx.rotate(a);

      // Pouch shadow
      ctx.globalAlpha = 0.55;
      ctx.fillStyle = 'rgba(0,0,0,0.55)';
      ctx.beginPath();
      ctx.roundRect(-19 + 2, -12 + 3, 38, 24, 8);
      ctx.fill();

      // Pouch body
      ctx.globalAlpha = 1;
      const lg = ctx.createLinearGradient(-20, 0, 20, 0);
      lg.addColorStop(0, '#2b1a12');
      lg.addColorStop(0.45, '#6d4c41');
      lg.addColorStop(1, '#1b100c');
      ctx.fillStyle = lg;
      ctx.beginPath();
      ctx.roundRect(-19, -12, 38, 24, 8);
      ctx.fill();
      ctx.strokeStyle = 'rgba(0,0,0,0.35)';
      ctx.lineWidth = 2;
      ctx.stroke();

      // Stitch line
      ctx.strokeStyle = 'rgba(255,255,255,0.14)';
      ctx.lineWidth = 1;
      ctx.setLineDash([3, 3]);
      ctx.beginPath();
      ctx.roundRect(-14, -7, 28, 14, 6);
      ctx.stroke();
      ctx.setLineDash([]);
      ctx.restore();

      // Projectile (gem)
      drawProjectile(ctx, pouch.x, pouch.y, bubbleRadius, selectedColorRef.current, isDraggingNow);
    }
  };

  const renderHeroGamePreview = (ctx: CanvasRenderingContext2D, w: number, h: number, t: number) => {
    // Background
    const bg = ctx.createLinearGradient(0, 0, 0, h);
    bg.addColorStop(0, '#050705');
    bg.addColorStop(1, '#0c120c');
    ctx.fillStyle = bg;
    ctx.fillRect(0, 0, w, h);

    // Subtle perspective grid for 3D feel
    const horizonY = h * 0.28;
    ctx.save();
    ctx.globalAlpha = 0.18;
    ctx.strokeStyle = 'rgba(129,199,132,0.35)';
    ctx.lineWidth = 1;

    // Converging lines
    for (let i = -10; i <= 10; i++) {
      const x0 = (w / 2) + i * (w * 0.09);
      ctx.beginPath();
      ctx.moveTo(x0, h);
      ctx.lineTo(w / 2, horizonY);
      ctx.stroke();
    }
    // Horizontal lines (denser near horizon)
    for (let i = 0; i < 10; i++) {
      const p = i / 10;
      const y = horizonY + Math.pow(p, 1.6) * (h - horizonY);
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(w, y);
      ctx.stroke();
    }
    ctx.restore();

    // 3D-ish game board plane
    const planeTop = horizonY + 18;
    const planeBottom = h * 0.92;
    const leftTop = { x: w * 0.18, y: planeTop };
    const rightTop = { x: w * 0.82, y: planeTop };
    const leftBottom = { x: w * 0.05, y: planeBottom };
    const rightBottom = { x: w * 0.95, y: planeBottom };

    ctx.save();
    ctx.beginPath();
    ctx.moveTo(leftTop.x, leftTop.y);
    ctx.lineTo(rightTop.x, rightTop.y);
    ctx.lineTo(rightBottom.x, rightBottom.y);
    ctx.lineTo(leftBottom.x, leftBottom.y);
    ctx.closePath();

    const planeGrad = ctx.createLinearGradient(0, planeTop, 0, planeBottom);
    planeGrad.addColorStop(0, 'rgba(255,255,255,0.04)');
    planeGrad.addColorStop(1, 'rgba(0,0,0,0.28)');
    ctx.fillStyle = planeGrad;
    ctx.fill();

    ctx.strokeStyle = 'rgba(255,255,255,0.10)';
    ctx.lineWidth = 2;
    ctx.stroke();
    ctx.restore();

    // Floating "bubbles" (birds) with depth scaling
    const baseR = Math.min(w, h) * 0.05;
    const wave = Math.sin(t / 900) * 6;

    const birds: Array<{ x: number; y: number; color: BubbleColor; depth: number }> = [
      { x: w * 0.38, y: h * 0.46 + wave, color: 'blue', depth: 0.35 },
      { x: w * 0.52, y: h * 0.50 - wave * 0.4, color: 'green', depth: 0.45 },
      { x: w * 0.65, y: h * 0.42 + wave * 0.7, color: 'red', depth: 0.28 },
      { x: w * 0.58, y: h * 0.60, color: 'purple', depth: 0.62 },
      { x: w * 0.44, y: h * 0.63 - wave * 0.3, color: 'yellow', depth: 0.66 },
    ];

    birds
      .slice()
      .sort((a, b) => a.depth - b.depth)
      .forEach((b) => {
        const scale = 0.7 + b.depth * 0.7;
        drawBird(ctx, b.x, b.y, baseR * scale, b.color, false, 1.0);
      });

    // Slingshot preview at bottom
    const previewAnchor = { x: w / 2, y: h * 0.86 };
    const previewPouch = { x: w / 2, y: h * 0.78 };
    const previewTension = 0.35;

    // Re-use the 3D slingshot renderer by temporarily setting refs (no gameplay state change)
    const prevAnchor = anchorPos.current;
    const prevBall = ballPos.current;
    anchorPos.current = previewAnchor;
    ballPos.current = previewPouch;
    const prevSelected = selectedColorRef.current;
    selectedColorRef.current = 'blue';

    const prevSnap = bandSnapRef.current;
    bandSnapRef.current = 0;
    drawSlingshot3D(ctx, t, previewTension, 0, true, false);
    bandSnapRef.current = prevSnap;

    selectedColorRef.current = prevSelected;
    anchorPos.current = prevAnchor;
    ballPos.current = prevBall;

    // Top vignette + glow edge
    ctx.save();
    const vign = ctx.createRadialGradient(w / 2, h / 2, Math.min(w, h) * 0.15, w / 2, h / 2, Math.max(w, h) * 0.7);
    vign.addColorStop(0, 'rgba(0,0,0,0)');
    vign.addColorStop(1, 'rgba(0,0,0,0.55)');
    ctx.fillStyle = vign;
    ctx.fillRect(0, 0, w, h);
    ctx.restore();
  };

  // Landing hero "image" preview (responsive canvas)
  useEffect(() => {
    if (gameState !== 'landing' || !heroImageCanvasRef.current) return;
    const canvas = heroImageCanvasRef.current;
    const ctx = canvas.getContext('2d')!;
    let raf: number;

    const resizeAndRender = () => {
      const parent = canvas.parentElement;
      if (!parent) return;
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      const cssW = parent.clientWidth;
      const cssH = parent.clientHeight;
      canvas.width = Math.max(1, Math.floor(cssW * dpr));
      canvas.height = Math.max(1, Math.floor(cssH * dpr));
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };

    const render = (time: number) => {
      const parent = canvas.parentElement;
      if (!parent) return;
      const w = parent.clientWidth;
      const h = parent.clientHeight;
      ctx.clearRect(0, 0, w, h);
      renderHeroGamePreview(ctx, w, h, time);
      raf = requestAnimationFrame(render);
    };

    const onResize = () => resizeAndRender();
    window.addEventListener('resize', onResize);
    resizeAndRender();
    raf = requestAnimationFrame(render);

    return () => {
      cancelAnimationFrame(raf);
      window.removeEventListener('resize', onResize);
    };
  }, [gameState]);

  const drawBird = (ctx: CanvasRenderingContext2D, x: number, y: number, radius: number, colorKey: BubbleColor, glow: boolean = false, overrideScale: number = 1.0, flapPhase: number = 0, type: 'normal' | 'stone' | 'bomb' = 'normal') => {
    const time = performance.now() / 1000;
    
    if (type === 'stone') {
        ctx.save();
        ctx.translate(x, y);
        const r = radius * overrideScale;
        ctx.beginPath();
        for (let i = 0; i < 8; i++) {
            const a = (i * Math.PI * 2) / 8;
            const pr = r * (0.8 + Math.random() * 0.2);
            ctx.lineTo(Math.cos(a) * pr, Math.sin(a) * pr);
        }
        ctx.closePath();
        ctx.fillStyle = '#616161'; ctx.fill();
        ctx.strokeStyle = '#424242'; ctx.lineWidth = 2; ctx.stroke();
        ctx.restore();
        return;
    }

    if (type === 'bomb') {
        ctx.save();
        ctx.translate(x, y);
        const r = radius * overrideScale * (1 + Math.sin(time * 10) * 0.05);
        ctx.beginPath();
        ctx.arc(0, 0, r, 0, Math.PI * 2);
        ctx.fillStyle = '#212121'; ctx.fill();
        ctx.strokeStyle = '#ef5350'; ctx.lineWidth = 2; ctx.stroke();
        // Fuse
        ctx.beginPath(); ctx.moveTo(0, -r); ctx.lineTo(r * 0.5, -r * 1.5); ctx.strokeStyle = '#795548'; ctx.stroke();
        // Spark
        ctx.beginPath(); ctx.arc(r * 0.5, -r * 1.5, 3, 0, Math.PI * 2); ctx.fillStyle = '#ffeb3b'; ctx.fill();
        ctx.restore();
        return;
    }

    const config = COLOR_CONFIG[colorKey];
    const baseColor = config.hex;
    const movementVal = flapPhase > 0 ? (Math.sin(flapPhase) + 1) / 2 : (Math.sin(time * 3) + 1) / 2;
    const breatheScale = 1.0 + (flapPhase > 0 ? movementVal * 0.2 : movementVal * 0.03);
    const finalRadius = radius * overrideScale * breatheScale;
    ctx.save();
    if (glow) { ctx.shadowBlur = 15; ctx.shadowColor = baseColor; }
    if (overrideScale >= 1.0) { ctx.beginPath(); ctx.ellipse(x, y + finalRadius * 1.1, finalRadius * 0.6, finalRadius * 0.2, 0, 0, Math.PI * 2); ctx.fillStyle = 'rgba(0,0,0,0.2)'; ctx.fill(); }
    if (flapPhase > 0) {
        ctx.save(); ctx.fillStyle = adjustColor(baseColor, -40);
        const wingWidth = finalRadius * 0.8; const wingHeight = finalRadius * 0.4 * (1.0 - movementVal);
        ctx.beginPath(); ctx.ellipse(x - finalRadius * 0.8, y - finalRadius * 0.2, wingWidth, wingHeight, -0.4, 0, Math.PI * 2); ctx.fill();
        ctx.beginPath(); ctx.ellipse(x + finalRadius * 0.8, y - finalRadius * 0.2, wingWidth, wingHeight, 0.4, 0, Math.PI * 2); ctx.fill();
        ctx.restore();
    }
    ctx.beginPath(); ctx.ellipse(x, y + finalRadius * 0.1, finalRadius * 1.0, finalRadius * 0.85, 0, 0, Math.PI * 2); ctx.fillStyle = baseColor; ctx.fill();
    ctx.beginPath(); ctx.ellipse(x, y + finalRadius * 0.35, finalRadius * 0.65, finalRadius * 0.45, 0, 0, Math.PI * 2); ctx.fillStyle = adjustColor(baseColor, 50); ctx.fill();
    ctx.beginPath(); ctx.moveTo(x - finalRadius * 0.2, y - finalRadius * 0.1); ctx.lineTo(x + finalRadius * 0.2, y - finalRadius * 0.1); ctx.lineTo(x, y + finalRadius * 0.2);
    ctx.fillStyle = '#ff9800'; ctx.fill();
    const blink = Math.sin(time * 0.5) > 0.95 ? 0.1 : 1.0;
    ctx.fillStyle = 'white'; ctx.beginPath(); ctx.ellipse(x - finalRadius * 0.3, y - finalRadius * 0.35, finalRadius * 0.18, finalRadius * 0.18 * blink, 0, 0, Math.PI * 2); ctx.ellipse(x + finalRadius * 0.3, y - finalRadius * 0.35, finalRadius * 0.18, finalRadius * 0.18 * blink, 0, 0, Math.PI * 2); ctx.fill();
    if (blink > 0.5) { ctx.fillStyle = 'black'; ctx.beginPath(); ctx.arc(x - finalRadius * 0.3, y - finalRadius * 0.35, finalRadius * 0.08, 0, Math.PI * 2); ctx.arc(x + finalRadius * 0.3, y - finalRadius * 0.35, finalRadius * 0.08, 0, Math.PI * 2); ctx.fill(); }
    ctx.restore();
  };

  const createRescueFlightAnimation = (x: number, y: number, color: BubbleColor) => {
    flyingBirds.current.push({ x, y, vx: (Math.random() - 0.5) * 8, vy: -5 - Math.random() * 10, color, life: 1.0, scale: 1.0, flapPhase: 0 });
  };

  const createFeatherExplosion = (x: number, y: number, color: string) => {
    for (let i = 0; i < 20; i++) {
        particles.current.push({ x, y, vx: (Math.random() - 0.5) * 12, vy: (Math.random() - 0.5) * 12 - 5, rotation: Math.random() * Math.PI * 2, vr: (Math.random() - 0.5) * 0.2, life: 1.0 + Math.random() * 0.5, color, size: 4 + Math.random() * 6 });
    }
  };

  const createFlightTrail = (x: number, y: number, color: string) => {
    particles.current.push({ x, y, vx: (Math.random() - 0.5) * 2, vy: (Math.random() - 0.5) * 2, life: 0.6, color, size: 2 + Math.random() * 3 });
  };

  const drawParallaxBackground = (ctx: CanvasRenderingContext2D, width: number, height: number, time: number) => {
    const mouseXRatio = (mousePos.current.x - width / 2) / (width / 2);
    ctx.save(); const l1Offset = mouseXRatio * 20 + Math.sin(time / 2000) * 10; ctx.fillStyle = '#081008'; ctx.beginPath(); ctx.moveTo(0, height);
    for (let i = 0; i <= width; i += 100) { const hillHeight = 150 + Math.sin(i / 300 + time / 10000) * 50; ctx.lineTo(i + l1Offset, height - hillHeight); }
    ctx.lineTo(width, height); ctx.fill(); ctx.restore();
    ctx.save(); const l2Offset = mouseXRatio * 50 + Math.sin(time / 1500) * 15; ctx.fillStyle = '#0a160a';
    for (let i = -200; i < width + 200; i += 120) { const x = i + l2Offset; const yBase = height - 100 + Math.sin(i / 200) * 20; ctx.beginPath(); ctx.moveTo(x, yBase); ctx.lineTo(x + 40, yBase - 150); ctx.lineTo(x + 80, yBase); ctx.fill(); }
    ctx.restore();
    ctx.save(); const l3Offset = mouseXRatio * 120 + Math.sin(time / 1000) * 20; ctx.fillStyle = '#0c1a0c';
    for (let i = -300; i < width + 300; i += 250) { const x = i + l3Offset; const yBase = height - 40; ctx.beginPath(); ctx.moveTo(x, yBase); ctx.quadraticCurveTo(x + 50, yBase - 200, x + 100, yBase); ctx.fill(); ctx.beginPath(); ctx.moveTo(x + 80, yBase); ctx.quadraticCurveTo(x + 130, yBase - 180, x + 180, yBase); ctx.fill(); }
    ctx.restore();
  };

  useEffect(() => {
    if (!canvasRef.current || !gameContainerRef.current) return;
    const container = gameContainerRef.current;
    
    const handleResize = () => {
        if (!canvasRef.current || !container) return;
        const width = container.clientWidth;
        const height = container.clientHeight;
        canvasRef.current.width = width; canvasRef.current.height = height;
        const padding = 20;
        const calcRadius = Math.floor((width - padding) / 24);
        const clampedRadius = Math.min(Math.max(calcRadius, 14), 24);
        setBubbleRadius(clampedRadius);
        const hudOffset = width < 500 ? 120 : 140;
        setTopOffset(hudOffset);
        anchorPos.current = { x: width / 2, y: height - SLINGSHOT_BOTTOM_OFFSET };
        ballPos.current = { ...anchorPos.current };
        bubbles.current.forEach(b => {
            const p = getBubblePos(b.row, b.col, width, clampedRadius, hudOffset);
            b.x = p.x; b.y = p.y;
        });
    };

    window.addEventListener('resize', handleResize);
    handleResize();

    const canvas = canvasRef.current, ctx = canvas.getContext('2d', { willReadFrequently: true })!;

    const handleMouseDown = (e: MouseEvent | TouchEvent) => { 
        if (gameState !== 'playing') return;
        initAudio(); 
        const rect = canvas.getBoundingClientRect();
        const clientX = 'touches' in e ? (e as TouchEvent).touches[0].clientX : (e as MouseEvent).clientX;
        const clientY = 'touches' in e ? (e as TouchEvent).touches[0].clientY : (e as MouseEvent).clientY;
        const x = clientX - rect.left, y = clientY - rect.top; 
        const distToBall = Math.sqrt(Math.pow(x - ballPos.current.x, 2) + Math.pow(y - ballPos.current.y, 2)); 
        if (distToBall < 100 && !isFlying.current) isDragging.current = true;
    };
    const handleMouseMove = (e: MouseEvent | TouchEvent) => { 
        const rect = canvas.getBoundingClientRect(); 
        const clientX = 'touches' in e ? (e as TouchEvent).touches[0].clientX : (e as MouseEvent).clientX;
        const clientY = 'touches' in e ? (e as TouchEvent).touches[0].clientY : (e as MouseEvent).clientY;
        mousePos.current = { x: clientX - rect.left, y: clientY - rect.top }; 
    };
    const handleMouseUp = () => { 
        if (isDragging.current) { 
            isDragging.current = false; 
            const dx = anchorPos.current.x - ballPos.current.x, dy = anchorPos.current.y - ballPos.current.y; 
            if (Math.sqrt(dx*dx + dy*dy) > 30) { 
                isFlying.current = true; flightStartTime.current = performance.now(); 
                const p = Math.min(Math.sqrt(dx*dx+dy*dy)/MAX_DRAG_DIST, 1.0); 
                const m = MIN_FORCE_MULT+(MAX_FORCE_MULT-MIN_FORCE_MULT)*p*p; 
                ballVel.current = { x: dx*m, y: dy*m }; 
                playLaunchSound(); bandSnapRef.current = 1.0; frameRecoilRef.current = 1.0;
                setShotsUntilWave(prev => { 
                    if (prev <= 1) { 
                        shiftBoardDown(); 
                        return Math.max(3, 7 - Math.floor(level / 4)); 
                    } 
                    return prev - 1; 
                }); 
            } else ballPos.current = { ...anchorPos.current }; 
        } 
    };

    canvas.addEventListener('mousedown', handleMouseDown as EventListener);
    canvas.addEventListener('touchstart', handleMouseDown as EventListener);
    window.addEventListener('mousemove', handleMouseMove as EventListener);
    window.addEventListener('touchmove', handleMouseMove as EventListener);
    window.addEventListener('mouseup', handleMouseUp);
    window.addEventListener('touchend', handleMouseUp);

    let animationFrameId: number;
    const tick = (time: number) => {
      ctx.clearRect(0, 0, canvas.width, canvas.height);
      const bgGrad = ctx.createLinearGradient(0,0,0,canvas.height); bgGrad.addColorStop(0, '#050705'); bgGrad.addColorStop(1, '#0c120c');
      ctx.fillStyle = bgGrad; ctx.fillRect(0,0,canvas.width, canvas.height);
      drawParallaxBackground(ctx, canvas.width, canvas.height, time);
      fireflies.current.forEach(f => { f.x += f.vx; f.y += f.vy; if(f.x < 0) f.x = canvas.width; if(f.x > canvas.width) f.x = 0; if(f.y < 0) f.y = canvas.height; if(f.y > canvas.height) f.y = 0; const glow = (Math.sin(time/500 + f.phase) + 1) / 2; ctx.save(); ctx.globalAlpha = glow * 0.8; ctx.shadowBlur = 8; ctx.shadowColor = '#fff59d'; ctx.fillStyle = '#fff59d'; ctx.beginPath(); ctx.arc(f.x, f.y, f.size, 0, Math.PI*2); ctx.fill(); ctx.restore(); });
      
      if (gameState !== 'landing') {
        const rowHeight = bubbleRadius * 2.2;
        const dangerY = bubbleRadius + topOffset + DANGER_ROW_LIMIT * rowHeight + bubbleRadius; 
        const dGradient = ctx.createLinearGradient(0, dangerY, 0, dangerY + 80); dGradient.addColorStop(0, 'rgba(239, 83, 80, 0.4)'); dGradient.addColorStop(1, 'transparent'); ctx.fillStyle = dGradient; ctx.fillRect(0, dangerY, canvas.width, 100);
        for (let i = flyingBirds.current.length - 1; i >= 0; i--) { const fb = flyingBirds.current[i]; fb.x += fb.vx; fb.y += fb.vy; fb.vy += 0.2; fb.scale -= 0.015; fb.flapPhase += 0.4; fb.life -= 0.015; if (fb.life <= 0 || fb.scale <= 0) { flyingBirds.current.splice(i, 1); } else { drawBird(ctx, fb.x, fb.y, bubbleRadius, fb.color, false, Math.max(0, fb.scale), fb.flapPhase); } }
        const tensionVal = isDragging.current ? Math.min(Math.sqrt(Math.pow(ballPos.current.x - anchorPos.current.x, 2) + Math.pow(ballPos.current.y - anchorPos.current.y, 2)) / MAX_DRAG_DIST, 1.0) : 0;
        const baseRecoilY = frameRecoilRef.current > 0 ? Math.sin(time * 0.05) * frameRecoilRef.current * 15 : 0;
        frameRecoilRef.current *= 0.92;
        if (isDragging.current && !isFlying.current) {
            const cappedDist = Math.min(Math.sqrt(Math.pow(mousePos.current.x - anchorPos.current.x, 2) + Math.pow(mousePos.current.y - anchorPos.current.y, 2)), MAX_DRAG_DIST);
            const angle = Math.atan2(mousePos.current.y - anchorPos.current.y, mousePos.current.x - anchorPos.current.x);
            ballPos.current.x = anchorPos.current.x + Math.cos(angle) * cappedDist;
            ballPos.current.y = anchorPos.current.y + Math.sin(angle) * cappedDist;
            if (Math.abs(cappedDist/MAX_DRAG_DIST - lastTensionRef.current) > 0.05) { playPullSwoosh(cappedDist/MAX_DRAG_DIST); lastTensionRef.current = cappedDist/MAX_DRAG_DIST; }
            if (cappedDist > 30) { 
                const m = MIN_FORCE_MULT+(MAX_FORCE_MULT-MIN_FORCE_MULT)*Math.pow(cappedDist/MAX_DRAG_DIST, 2);
                const tvx = (anchorPos.current.x - ballPos.current.x)*m, tvy = (anchorPos.current.y - ballPos.current.y)*m;
                ctx.save(); for(let i=1; i<=12; i++) { const tx = ballPos.current.x + tvx * i * 5, ty = ballPos.current.y + tvy * i * 5; ctx.fillStyle = `rgba(255, 255, 255, ${Math.max(0, 0.7 - i/12)})`; ctx.beginPath(); ctx.arc(tx, ty, Math.max(0, 4 - i/3), 0, Math.PI*2); ctx.fill(); } ctx.restore(); 
            }
        } else if (!isFlying.current) { ballPos.current.x += (anchorPos.current.x - ballPos.current.x) * 0.25; ballPos.current.y += (anchorPos.current.y - ballPos.current.y) * 0.25; }
        drawSlingshot3D(ctx, time, tensionVal, baseRecoilY, isDragging.current, isFlying.current);
        if (isFlying.current) {
            createFlightTrail(ballPos.current.x, ballPos.current.y, COLOR_CONFIG[selectedColorRef.current].hex);
            if (performance.now() - flightStartTime.current > 5000) { isFlying.current = false; ballPos.current = { ...anchorPos.current }; }
            else {
                for (let i = 0; i < 5; i++) {
                    ballPos.current.x += ballVel.current.x/5; ballPos.current.y += ballVel.current.y/5;
                    if (ballPos.current.x < bubbleRadius || ballPos.current.x > canvas.width - bubbleRadius) ballVel.current.x *= -1;
                    const hit = bubbles.current.find(b => b.active && Math.sqrt(Math.pow(ballPos.current.x - b.x, 2) + Math.pow(ballPos.current.y - b.y, 2)) < bubbleRadius * 1.8);
                    if (hit || ballPos.current.y < bubbleRadius) {
                        isFlying.current = false; let bDist = Infinity, bPos = { row: 0, col: 0, x: 0, y: 0 };
                        for (let r = 0; r < GRID_ROWS; r++) { for (let c = 0; c < (r%2!==0?GRID_COLS-1:GRID_COLS); c++) { const p = getBubblePos(r,c,canvas.width, bubbleRadius, topOffset); if (bubbles.current.some(b => b.active && b.row === r && b.col === c)) continue; const d = Math.sqrt(Math.pow(ballPos.current.x-p.x,2)+Math.pow(ballPos.current.y-p.y,2)); if (d < bDist) { bDist=d; bPos={row:r,col:c,x:p.x,y:p.y}; } } }
                        const nb: Bubble = { 
                            id: `b-${Date.now()}-${Math.random()}`, 
                            ...bPos, 
                            color: selectedColorRef.current, 
                            active: true,
                            type: 'normal'
                        }; 
                        bubbles.current.push(nb); 
                        checkMatches(nb); 
                        updateAvailableColors();
                        if (bubbles.current.some(b => b.active && b.row >= DANGER_ROW_LIMIT)) setGameState('gameover');
                        ballPos.current = { ...anchorPos.current }; break;
                    }
                }
            }
        }
        bubbles.current.forEach(b => { if (b.active) drawBird(ctx, b.x, b.y, bubbleRadius, b.color, false, 1.0, 0, b.type); });
      }

      for (let i = particles.current.length - 1; i >= 0; i--) { const p = particles.current[i]; p.x += p.vx; p.y += p.vy; p.life -= 0.025; if (p.life <= 0) particles.current.splice(i, 1); else { ctx.save(); ctx.globalAlpha = Math.min(1, p.life); ctx.fillStyle = p.color; ctx.translate(p.x, p.y); if(p.rotation !== undefined) ctx.rotate(p.rotation); ctx.beginPath(); if(p.rotation !== undefined) ctx.ellipse(0, 0, Math.max(0.1, p.size || 8), Math.max(0.1, (p.size || 8) * 0.4), 0, 0, Math.PI*2); else ctx.arc(0, 0, Math.max(0.1, p.size || 2), 0, Math.PI*2); ctx.fill(); ctx.restore(); } }
      animationFrameId = requestAnimationFrame(tick);
    };
    animationFrameId = requestAnimationFrame(tick);
    return () => { 
        cancelAnimationFrame(animationFrameId); window.removeEventListener('resize', handleResize);
        canvas.removeEventListener('mousedown', handleMouseDown as EventListener); canvas.removeEventListener('touchstart', handleMouseDown as EventListener);
        window.removeEventListener('mousemove', handleMouseMove as EventListener); window.removeEventListener('touchmove', handleMouseMove as EventListener);
        window.removeEventListener('mouseup', handleMouseUp); window.removeEventListener('touchend', handleMouseUp);
    };
  }, [initGrid, gameState, level, bubbleRadius, topOffset, getBubblePos, shiftBoardDown, playAmbientChirp, playOwlHoot, explodeBomb]);

  return (
    <div ref={gameContainerRef} className="flex w-full h-[100dvh] min-h-[100dvh] bg-[#0c120c] overflow-hidden font-roboto text-[#e3e3e3] select-none">
      <div className="flex-1 relative h-full overflow-hidden cursor-crosshair">
        <canvas ref={canvasRef} className="absolute inset-0 touch-none" />

        {/* Cinematic Landing Page */}
        {gameState === 'landing' && (
          <div className="absolute inset-0 z-50 flex flex-col items-center justify-start p-4 py-6 sm:py-10 overflow-y-auto no-scrollbar">
                <canvas ref={bg3DCanvasRef} className="absolute inset-0 pointer-events-none opacity-40" />
            <div className="max-w-4xl w-full flex flex-col items-center gap-4 sm:gap-6 text-center animate-in fade-in zoom-in duration-1000 relative z-10">
              <div className="relative w-full max-w-[240px] sm:max-w-[320px] aspect-square flex items-center justify-center">
                        <canvas ref={heroCanvasRef} width={320} height={320} className="w-full h-full drop-shadow-[0_0_80px_rgba(66,165,245,0.3)]" />
                        <div className="absolute inset-0 bg-gradient-to-t from-black/30 to-transparent pointer-events-none rounded-full" />
                    </div>
                    <div className="relative mb-4">
                <h1 className="text-4xl sm:text-6xl md:text-8xl font-black text-white tracking-tighter italic uppercase drop-shadow-[0_15px_45px_rgba(0,0,0,0.9)] [text-shadow:_0_0_20px_rgba(255,255,255,0.2)]">
                  Slingshot Bird Rescue
                        </h1>
                        <div className="flex items-center justify-center gap-4 mt-2">
                             <div className="h-[2px] w-12 bg-gradient-to-r from-transparent to-[#81c784]" />
                   <p className="text-[#81c784] font-black tracking-[0.45em] sm:tracking-[0.6em] uppercase text-[10px] sm:text-sm md:text-lg">Night Forest Edition</p>
                             <div className="h-[2px] w-12 bg-gradient-to-l from-transparent to-[#81c784]" />
                        </div>
                    </div>

                    {/* Hero 3D gameplay image */}
                    <div className="w-full max-w-4xl px-2">
                      <div className="relative w-full h-[190px] sm:h-auto sm:aspect-video rounded-[24px] sm:rounded-[32px] overflow-hidden border border-white/10 bg-black/20 shadow-2xl">
                        <canvas ref={heroImageCanvasRef} className="absolute inset-0 w-full h-full" />
                        <div className="absolute inset-0 pointer-events-none bg-gradient-to-t from-black/50 via-transparent to-black/10" />
                      </div>
                    </div>
                    <div className="grid grid-cols-2 md:grid-cols-4 gap-3 sm:gap-4 w-full px-2 sm:px-4">
                        {[
                            { icon: <Target className="w-8 h-8 text-[#42a5f5]" />, title: "Precision", desc: "Physics-based slingshot mechanics." },
                            { icon: <Mountain className="w-8 h-8 text-[#616161]" />, title: "Stones", desc: "Unmatchable blockers added at higher levels." },
                            { icon: <Bomb className="w-8 h-8 text-[#ef5350]" />, title: "Bombs", desc: "Special crystals for mass rescues." },
                            { icon: <ShieldAlert className="w-8 h-8 text-[#ef5350]" />, title: "Waves", desc: "Rising difficulty patterns to overcome." }
                        ].map((feat, idx) => (
                        <div key={idx} className="group relative bg-white/5 border border-white/10 p-3 sm:p-5 rounded-[20px] sm:rounded-[28px] backdrop-blur-xl transition-all duration-500 hover:scale-105 hover:-translate-y-2 hover:bg-white/15 hover:border-[#81c784]/40 hover:shadow-[0_20px_40px_rgba(0,0,0,0.5)] flex flex-col items-center">
                          <div className="mb-2 sm:mb-3 transition-transform duration-500 group-hover:rotate-12 group-hover:scale-110">{feat.icon}</div>
                          <h3 className="font-black text-white text-[11px] sm:text-base uppercase tracking-tight">{feat.title}</h3>
                          <p className="text-[9px] sm:text-[10px] text-[#c4c7c5] mt-1 leading-relaxed opacity-80 group-hover:opacity-100">{feat.desc}</p>
                            </div>
                        ))}
                    </div>
                    <div className="flex flex-col items-center gap-4 sm:gap-6 w-full max-w-sm mt-2 sm:mt-4">
                        <button 
                            onClick={startGame}
                        className="group relative w-full py-4 sm:py-6 bg-[#81c784] hover:bg-[#a5d6a7] text-[#0c120c] rounded-[32px] sm:rounded-[40px] font-black text-xl sm:text-2xl flex items-center justify-center gap-4 transition-all shadow-[0_15px_40px_rgba(129,199,132,0.4)] hover:scale-[1.03] active:scale-95 overflow-hidden"
                        >
                            <div className="absolute inset-0 bg-white/30 translate-x-[-150%] group-hover:translate-x-[150%] transition-transform duration-1000 skew-x-[45deg]" />
                            <Play size={28} className="fill-current" /> START MISSION
                        </button>
                        <div className="flex gap-4">
                             <div className="bg-black/50 border border-white/10 px-6 py-2.5 rounded-full flex items-center gap-3 shadow-2xl backdrop-blur-xl hover:border-white/20 transition-all">
                                 <Medal className="w-4 h-4 text-[#ffd54f]" />
                                 <span className="text-[10px] font-black uppercase tracking-widest text-[#c4c7c5]">Best Score: <span className="text-white ml-1">{highScore.toLocaleString()}</span></span>
                             </div>
                             <button onClick={() => { initAudio(); setSoundEnabled(!soundEnabled); }} className="bg-black/50 border border-white/10 p-2.5 rounded-full shadow-2xl backdrop-blur-xl text-white hover:bg-white/10 transition-colors">
                                {soundEnabled ? <Volume2 className="w-4 h-4 text-[#81c784]" /> : <VolumeX className="w-4 h-4 text-gray-500" />}
                             </button>
                        </div>
                    </div>
                </div>
            </div>
        )}

        {gameState === 'cleared' && (
            <div className="absolute inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm">
                <div className="bg-[#1b241b] p-8 md:p-10 rounded-[40px] border border-[#81c784]/30 text-center max-w-[90%] md:max-w-sm shadow-[0_0_50px_rgba(129,199,132,0.2)]">
                    <Sparkles className="w-12 h-12 text-[#81c784] mx-auto mb-6 animate-pulse" />
                    <h2 className="text-3xl md:text-4xl font-black text-white mb-2 italic">FLIGHT CLEAR!</h2>
                    <p className="text-gray-400 text-sm mb-6">Rescue mission successful. Moving to next forest sector.</p>
                    <button onClick={nextLevel} className="w-full py-4 bg-[#81c784] hover:bg-[#a5d6a7] text-[#0c120c] rounded-2xl font-black text-lg flex items-center justify-center gap-2 transition-all shadow-lg active:scale-95">CONTINUE <ChevronRight /></button>
                </div>
            </div>
        )}

        {gameState === 'gameover' && (
            <div className="absolute inset-0 z-50 flex items-center justify-center bg-black/80 backdrop-blur-md">
                <div className="bg-[#241b1b] p-8 md:p-10 rounded-[40px] border border-[#ef5350]/30 text-center max-w-[90%] md:max-w-sm shadow-[0_0_50px_rgba(239,83,80,0.2)]">
                    <AlertTriangle className="w-12 h-12 text-[#ef5350] mx-auto mb-6" />
                    <h2 className="text-3xl md:text-4xl font-black text-white mb-2 italic tracking-tighter uppercase">Rescue Failed</h2>
                    <p className="text-gray-400 text-sm mb-6">The birds reached the forest edge. Re-group and try again.</p>
                    <button onClick={resetGame} className="w-full py-4 bg-[#ef5350] hover:bg-[#ff8a80] text-white rounded-2xl font-black text-lg flex items-center justify-center gap-2 transition-all shadow-lg active:scale-95">RETRY MISSION <RotateCcw /></button>
                </div>
            </div>
        )}

        {gameState !== 'landing' && (
            <>
                <div className="absolute top-4 md:top-6 left-4 right-4 md:left-6 md:right-6 z-40 flex flex-wrap justify-between items-start pointer-events-none gap-2">
                    <div className="flex gap-2 md:gap-4 pointer-events-auto">
                        <div className="bg-[#1b241b]/90 backdrop-blur-md p-2 md:p-4 rounded-[20px] md:rounded-[28px] border border-[#2e3b2e] shadow-2xl flex items-center gap-2 md:gap-4 min-w-[100px] md:min-w-[140px] hover:border-[#81c784]/50 transition-colors">
                            <div className="bg-[#81c784]/20 p-1.5 md:p-2 rounded-full"><Trophy className="w-4 h-4 md:w-5 md:h-5 text-[#81c784]" /></div>
                            <div><p className="text-[8px] md:text-[10px] text-[#c4c7c5] uppercase tracking-tighter font-black leading-none">Score</p><p className="text-lg md:text-2xl font-black text-white">{score.toLocaleString()}</p></div>
                        </div>
                        <div className="bg-[#1b241b]/90 backdrop-blur-md p-2 md:p-4 rounded-[20px] md:rounded-[28px] border border-[#2e3b2e] shadow-2xl flex items-center gap-2 md:gap-4 min-w-[100px] md:min-w-[140px] hover:border-[#ffd54f]/50 transition-colors">
                            <div className="bg-[#ffd54f]/20 p-1.5 md:p-2 rounded-full"><Medal className="w-4 h-4 md:w-5 md:h-5 text-[#ffd54f]" /></div>
                            <div><p className="text-[8px] md:text-[10px] text-[#c4c7c5] uppercase tracking-tighter font-black leading-none">Best</p><p className="text-lg md:text-2xl font-black text-white">{highScore.toLocaleString()}</p></div>
                        </div>
                    </div>
                    <div className="flex gap-2 md:gap-4 pointer-events-auto items-center">
                        <div className={`bg-[#1b241b]/90 backdrop-blur-md p-2 md:p-4 rounded-[20px] md:rounded-[28px] border ${shotsUntilWave <= 1 ? 'border-red-500 animate-pulse' : 'border-[#2e3b2e]'} shadow-2xl flex items-center gap-2 md:gap-4 min-w-[80px] md:min-w-[120px]`}>
                            <ArrowDownCircle className={`w-4 h-4 md:w-5 md:h-5 ${shotsUntilWave <= 1 ? 'text-red-500' : 'text-gray-400'}`} />
                            <div><p className="text-[8px] md:text-[10px] text-[#c4c7c5] uppercase tracking-tighter font-black leading-none">Wave</p><p className="text-lg md:text-2xl font-black text-white">{shotsUntilWave}</p></div>
                        </div>
                        <button onClick={() => { initAudio(); setSoundEnabled(!soundEnabled); }} className="bg-[#1b241b]/90 p-2.5 md:p-4 rounded-full border border-[#2e3b2e] shadow-2xl text-white hover:bg-[#2e3b2e] transition-all active:scale-90">
                            {soundEnabled ? <Volume2 className="w-4 h-4 md:w-5 md:h-5 text-[#81c784]" /> : <VolumeX className="w-4 h-4 md:w-5 md:h-5 text-gray-500" />}
                        </button>
                        <div className="bg-[#1b241b]/90 backdrop-blur-md p-2 md:p-4 rounded-[20px] md:rounded-[28px] border border-[#2e3b2e] shadow-2xl flex items-center gap-2 md:gap-4 min-w-[60px] md:min-w-[100px]">
                            <ChevronRight className="w-4 h-4 md:w-5 md:h-5 text-[#42a5f5]" />
                            <div><p className="text-[8px] md:text-[10px] text-[#c4c7c5] uppercase tracking-tighter font-black leading-none">Lvl</p><p className="text-lg md:text-2xl font-black text-white">{level}</p></div>
                        </div>
                    </div>
                </div>

                <div className="absolute bottom-4 md:bottom-6 left-1/2 -translate-x-1/2 z-40 flex flex-col items-center gap-2 w-full max-w-[95%]">
                    <p className="text-[8px] md:text-[10px] text-gray-500 uppercase tracking-[0.2em] md:tracking-[0.3em] font-black animate-pulse">Switch Magic Ammo</p>
                    <div className="flex gap-2 md:gap-4 bg-[#1b241b]/90 px-3 md:px-6 py-2 md:py-4 rounded-[20px] md:rounded-[32px] border border-[#2e3b2e] shadow-2xl items-center overflow-x-auto no-scrollbar max-w-full">
                        {availableColors.length > 0 && COLOR_KEYS.filter(c => availableColors.includes(c)).map(color => {
                            const isSel = selectedColor === color;
                            return (
                                <button key={color} onClick={() => { initAudio(); setSelectedColor(color); }} className={`relative w-10 h-10 md:w-14 md:h-14 rounded-xl transition-all duration-300 transform flex items-center justify-center active:scale-95 flex-shrink-0 ${isSel ? 'scale-110 md:scale-125 ring-2 md:ring-4 ring-white/50 z-10' : 'opacity-80 hover:scale-105'}`} style={{ 
                                    background: `linear-gradient(135deg, ${COLOR_CONFIG[color].hex}, ${adjustColor(COLOR_CONFIG[color].hex, -60)})`, 
                                    boxShadow: isSel ? `0 0 25px ${COLOR_CONFIG[color].hex}` : '0 4px 6px rgba(0,0,0,0.3)',
                                    clipPath: 'polygon(50% 0%, 100% 25%, 100% 75%, 50% 100%, 0% 75%, 0% 25%)'
                                }}>
                                    <Zap className={`w-4 h-4 md:w-6 md:h-6 text-white/90 ${isSel ? 'opacity-100' : 'opacity-0'}`} />
                                </button>
                            );
                        })}
                    </div>
                </div>

                {!isDragging.current && !isFlying.current && gameState === 'playing' && (
                    <div className="absolute bottom-24 md:bottom-32 left-1/2 -translate-x-1/2 z-30 pointer-events-none">
                        <div className="flex flex-col items-center gap-1 md:gap-2 bg-[#1b241b]/90 px-4 md:px-6 py-2 md:py-3 rounded-2xl border border-[#2e3b2e] backdrop-blur-sm animate-bounce">
                            <p className="text-[#e3e3e3] text-xs md:text-sm font-bold uppercase tracking-widest flex items-center gap-2">
                                <MousePointer2 size={12} className="text-[#81c784]" /> Launch Crystal
                            </p>
                        </div>
                    </div>
                )}
            </>
        )}
      </div>
    </div>
  );
};

export default BirdRescue;
