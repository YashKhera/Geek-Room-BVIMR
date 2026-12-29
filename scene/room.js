// The Geek Room, drawn from community data. Runs inside a WebView in RoomScene.kt, which owns all
// touch input and calls window.room. Renders only when something changes, so it is idle at rest.
import {
  AmbientLight, BoxGeometry, CanvasTexture, Color, CylinderGeometry, DirectionalLight, ExtrudeGeometry,
  Group, Mesh, MeshLambertMaterial, MeshBasicMaterial, OrthographicCamera, PCFSoftShadowMap, PlaneGeometry,
  Scene, Shape, Path, SRGBColorSpace, Vector2, WebGLRenderer
} from 'three'

const MARIGOLD = '#FFC22E', MAROON = '#5A1230', TOMATO = '#E4402B', SKY = '#8FD0EA', WHITE = '#FFFFFF'
const PAINT = [TOMATO, WHITE, MAROON, MARIGOLD]
const DAY = { wallL: '#8FD0EA', wallR: '#B4E0F2', floor: '#C9462F', ambient: 1.75, sun: 1.9 }
const NIGHT = { wallL: '#3F6F85', wallR: '#4F8399', floor: '#7E2A22', ambient: 1.25, sun: 0.9 }
const SIZE = 10, WALL = 6.2, MAX_HOOKS = 40, COLS = 8

const renderer = new WebGLRenderer({ antialias: true, alpha: true, powerPreference: 'low-power' })
renderer.setPixelRatio(Math.min(devicePixelRatio, 2))
renderer.shadowMap.enabled = true
renderer.shadowMap.type = PCFSoftShadowMap
document.body.append(renderer.domElement)

const scene = new Scene()
const camera = new OrthographicCamera()
const room = new Group()
scene.add(room)

const paint = color => new MeshLambertMaterial({ color })
const wallL = paint(DAY.wallL), wallR = paint(DAY.wallR), floor = paint(DAY.floor)
const ambient = new AmbientLight(WHITE, DAY.ambient)
const sun = new DirectionalLight(WHITE, DAY.sun)
sun.position.set(9, 14, 6)
sun.castShadow = true
sun.shadow.mapSize.set(1024, 1024)
Object.assign(sun.shadow.camera, { left: -11, right: 11, top: 11, bottom: -11, near: 1, far: 40 })
sun.shadow.normalBias = 0.04
sun.shadow.radius = 3
scene.add(ambient, sun)

function add(parent, geometry, material, x, y, z) {
  const mesh = new Mesh(geometry, material)
  mesh.position.set(x, y, z)
  mesh.castShadow = mesh.receiveShadow = true
  parent.add(mesh)
  return mesh
}
/** Box placed by its lowest corner, in room units measured from the back corner. */
function box(parent, material, x, y, z, w, h, d) {
  return add(parent, new BoxGeometry(w, h, d), material, x + w / 2 - SIZE / 2, y + h / 2, z + d / 2 - SIZE / 2)
}
function label(text, color, width, height) {
  const canvas = document.createElement('canvas')
  canvas.width = 128
  canvas.height = Math.round(128 * height / width)
  const g = canvas.getContext('2d')
  g.fillStyle = color
  g.textAlign = 'center'
  g.textBaseline = 'middle'
  g.font = `800 ${text.length > 2 ? 50 : 72}px sans-serif`
  g.fillText(text, 64, canvas.height / 2 + 4)
  const map = new CanvasTexture(canvas)
  map.colorSpace = SRGBColorSpace
  map.anisotropy = 4
  return new Mesh(new PlaneGeometry(width, height), new MeshBasicMaterial({ map, transparent: true }))
}
const inkOn = color => (color === WHITE || color === MARIGOLD || color === SKY ? '#3A0A1E' : WHITE)
function extrude(points, depth, hole) {
  const shape = new Shape(points.map(([x, y]) => new Vector2(x, y)))
  if (hole) shape.holes.push(new Path().absarc(0, hole, 0.07, 0, Math.PI * 2, true))
  return new ExtrudeGeometry(shape, { depth, bevelEnabled: false, curveSegments: 8 })
}

// ---- Fixed furniture -------------------------------------------------------------------------
box(room, floor, 0, -0.4, 0, SIZE, 0.4, SIZE)
box(room, wallL, -0.3, -0.4, -0.3, 0.3, WALL + 0.4, SIZE + 0.3)
box(room, wallR, 0, -0.4, -0.3, SIZE, WALL + 0.4, 0.3)
const people = new Group(), events = new Group(), projects = new Group(), lamp = new Group()
room.add(people, events, projects, lamp)

const maroon = paint(MAROON), marigold = paint(MARIGOLD), white = paint(WHITE)
for (const [x, z] of [[3.3, 1], [8.8, 1], [3.3, 3.1], [8.8, 3.1]]) box(projects, maroon, x, 0, z, 0.3, 1.9, 0.3)
box(projects, marigold, 3, 1.9, 0.75, 6.4, 0.3, 2.9)
box(room, maroon, 1.6, 0, 5.8, 1.1, 0.75, 3.2)
box(room, maroon, 1.6, 0.75, 5.8, 0.35, 0.85, 3.2)
box(room, paint('#E8A20C'), 3.5, 0, 6.2, 2.3, 0.03, 2.4)
box(room, white, 4, 0.03, 6.8, 1.3, 0.8, 1.3)
for (const [x, z] of [[7, 6.4], [7.7, 8]]) {
  add(room, new CylinderGeometry(0.5, 0.5, 0.16, 24), paint(TOMATO), x - 5, 0.95, z - 5)
  add(room, new CylinderGeometry(0.1, 0.32, 0.9, 16), maroon, x - 5, 0.45, z - 5)
}
// The standing lamp is lit while a meeting is live.
const shade = new MeshLambertMaterial({ color: MAROON, emissive: MARIGOLD, emissiveIntensity: 0 })
add(lamp, new CylinderGeometry(0.42, 0.42, 0.1, 24), maroon, 0, 0.05, 0)
add(lamp, new CylinderGeometry(0.05, 0.05, 2.3, 8), maroon, 0, 1.2, 0)
add(lamp, new CylinderGeometry(0.34, 0.62, 0.75, 28), shade, 0, 2.5, 0)
lamp.position.set(4.2, 0, 1.4)

// ---- Data ------------------------------------------------------------------------------------
const TAG = [[-0.24, 0.12], [0.24, 0.12], [0.4, -0.06], [0.4, -0.86], [-0.4, -0.86], [-0.4, -0.06]]
const tagShape = extrude(TAG, 0.07, -0.05)
const hookShape = new CylinderGeometry(0.05, 0.05, 0.22, 8).rotateX(Math.PI / 2)
let still = matchMedia('(prefers-reduced-motion: reduce)').matches
let tags = new Map(), started = false, entering = false, moves = []

function animate(ms, delay, step) {
  if (still) return step(1)
  step(0)
  moves.push({ start: performance.now() + delay, ms, step })
  wake()
}
const easeOut = t => 1 - (1 - t) ** 4

function clear(group, keep = 0) {
  for (const child of group.children.slice(keep)) {
    child.traverse(o => { o.material?.map?.dispose(); if (o.geometry !== tagShape && o.geometry !== hookShape) o.geometry?.dispose() })
    group.remove(child)
  }
}

function setPeople(list) {
  clear(people)
  const before = tags
  tags = new Map()
  const shown = list.slice(0, MAX_HOOKS)
  const rows = Math.max(3, Math.ceil(shown.length / COLS))
  const gapY = Math.min(1.25, 4.9 / rows), scale = Math.min(1, gapY / 1.2)
  let fresh = 0
  for (let i = 0; i < rows * COLS; i++) {
    const spot = new Group()
    // Faces the room: local x runs along the wall, local z points away from it.
    spot.rotation.y = Math.PI / 2
    spot.position.set(-5, 5.6 - Math.floor(i / COLS) * gapY, 4.35 - (i % COLS) * 1.2)
    const hook = new Mesh(hookShape, maroon)
    hook.position.z = 0.1
    spot.add(hook)
    people.add(spot)
    const person = shown[i]
    if (!person?.here) continue
    const color = PAINT[(i + Math.floor(i / COLS)) % PAINT.length]
    const tag = new Group()
    const card = new Mesh(tagShape, paint(color))
    card.castShadow = true
    const text = label(person.initials, inkOn(color), 0.72, 0.6)
    text.position.set(0, -0.48, 0.08)
    tag.add(card, text)
    tag.scale.setScalar(scale)
    tag.position.z = 0.1
    spot.add(tag)
    tags.set(person.id, tag)
    if (entering || (started && !before.has(person.id))) {
      animate(720, entering ? 120 + fresh++ * 28 : 0, t => {
        tag.visible = t > 0
        tag.position.z = 0.1 + (1 - easeOut(Math.min(1, t * 2))) * 1.6
        tag.rotation.z = Math.sin(t * 13) * 0.35 * (1 - t) ** 2
      })
    }
  }
}

function setEvents(list) {
  clear(events)
  list.slice(0, 3).forEach((event, i) => {
    const color = event.color, length = 1.7 + event.ready / 100 * 1.9
    const cloth = new Group()
    cloth.position.set(-4 + i * 3.05, 5.7, -4.92)
    const w = 2.2
    const flag = new Mesh(extrude([[0, 0], [w, 0], [w, -length], [w / 2, -length + 0.5], [0, -length]], 0.06), paint(color))
    flag.castShadow = true
    const rod = new Mesh(new CylinderGeometry(0.07, 0.07, w + 0.4, 10).rotateZ(Math.PI / 2), maroon)
    rod.position.set(w / 2, 0, 0.05)
    const text = label(`${event.ready}%`, inkOn(color), 1.8, 0.9)
    text.position.set(w / 2, -0.72, 0.08)
    cloth.add(flag, rod, text)
    events.add(cloth)
    if (entering) animate(700, 260 + i * 90, t => { cloth.scale.y = 0.05 + 0.95 * easeOut(t) })
  })
}

function setProjects(list) {
  clear(projects, 5)
  list.slice(0, 8).forEach((project, i) => {
    const x = 3.35 + (i % 4) * 1.48, z = 1 + Math.floor(i / 4) * 1.3
    const build = new Group()
    const color = [TOMATO, SKY, WHITE, MAROON][(i + Math.floor(i / 4)) % 4]
    if (project.shipped) {
      box(build, paint(color), x, 2.2, z, 1, 1.05, 0.95)
      box(build, white, x + 0.38, 2.2, z - 0.01, 0.24, 1.07, 0.97)
    } else {
      box(build, paint(color), x, 2.2, z, 1, 0.42, 0.95)
    }
    projects.add(build)
    if (entering) animate(600, 420 + i * 60, t => { build.position.y = (1 - easeOut(t)) * 2.4; build.visible = t > 0 })
  })
}

function setMood({ live, night }) {
  const mood = night ? NIGHT : DAY
  wallL.color = new Color(mood.wallL)
  wallR.color = new Color(mood.wallR)
  floor.color = new Color(mood.floor)
  ambient.intensity = mood.ambient
  sun.intensity = mood.sun
  shade.color = new Color(live ? MARIGOLD : MAROON)
  shade.emissiveIntensity = live ? 0.55 : 0
}

// ---- Drawing and input -----------------------------------------------------------------------
let turn = 0, target = 0, held = false, awake = false
function resize() {
  const w = innerWidth, h = innerHeight
  if (!w || !h) return
  renderer.setSize(w, h)
  const half = Math.max(7.5 * h / w, 6.75)
  Object.assign(camera, { left: -half * w / h, right: half * w / h, top: half, bottom: -half, near: 0.1, far: 80 })
  camera.position.set(20, 16.33 + 2.9, 20)
  camera.lookAt(0, 2.9, 0)
  camera.updateProjectionMatrix()
  wake()
}
function wake() {
  if (!awake) { awake = true; requestAnimationFrame(frame) }
}
function frame(now) {
  moves = moves.filter(m => {
    const t = Math.min(1, Math.max(0, (now - m.start) / m.ms))
    m.step(t)
    return t < 1
  })
  const rest = held ? target : (target *= 0.9)
  turn += (rest - turn) * (still ? 1 : 0.22)
  room.rotation.y = turn
  renderer.render(scene, camera)
  awake = moves.length > 0 || Math.abs(target - turn) > 0.0005 || (!held && Math.abs(target) > 0.0005)
  if (awake) requestAnimationFrame(frame)
}

window.room = {
  set(data) {
    still = still || !!data.still
    entering = !started && !data.settled
    setMood(data)
    setPeople(data.people)
    setEvents(data.events)
    setProjects(data.projects)
    started = true
    wake()
  },
  /** Sideways drag, as a share of the scene's width. */
  turn(amount) {
    held = true
    target = Math.max(-0.45, Math.min(0.45, target + amount * 1.4))
    wake()
  },
  release() {
    held = false
    if (still) target = 0
    wake()
  }
}
addEventListener('resize', resize)
resize()
