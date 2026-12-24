import { describe, expect, it } from "vitest";
import { passwordComplies, passwordStrength } from "./form";

describe("passwordStrength", () => {
  it("compte la longueur, la casse, le chiffre et le caractère spécial", () => {
    expect(passwordStrength("")).toBe(0);
    expect(passwordStrength("abc")).toBe(0);
    expect(passwordStrength("abcdefgh1")).toBe(1);
    expect(passwordStrength("Abcdefgh1")).toBe(2);
    expect(passwordStrength("Abcdefgh1!")).toBe(3);
    expect(passwordStrength("Abcdefghijk1!")).toBe(4);
  });
});

describe("passwordComplies", () => {
  it("exige 12 caractères, majuscule, minuscule, chiffre et caractère spécial", () => {
    expect(passwordComplies("Rk4%Tn8&Qp2#Zw")).toBe(true);
    expect(passwordComplies("Rk4%Tn8&Qp2")).toBe(false);
    expect(passwordComplies("rk4%tn8&qp2#zw")).toBe(false);
    expect(passwordComplies("Rk4Tn8Qp2Zwabc")).toBe(false);
  });
});
